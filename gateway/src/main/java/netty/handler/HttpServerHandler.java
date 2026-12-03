package netty.handler;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.util.ReferenceCountUtil;
import netty.PluginAttr;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import plugin.HttpRequest;
import plugin.HttpResponse;
import plugin.RequestContext;
import plugin.TcpPlugin;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 标准 HTTP 业务 handler：把 FullHttpRequest 转成插件 DTO，offload 到业务线程池调用 handle，
 * 再把插件返回的 HttpResponse 转成 FullHttpResponse 写回。
 * <p>
 * 真实 IP 解析优先级：X-Forwarded-For（第一个 IP） > X-Real-IP > TCP 直连 remoteAddress。
 * PROXY protocol 本次不处理，后续单独讨论。
 * </p>
 */
public class HttpServerHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final Logger log = LoggerFactory.getLogger(HttpServerHandler.class);

    private static final ExecutorService BIZ_POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "http-biz");
        t.setDaemon(true);
        return t;
    });

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest req) {
        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();
        if (plugin == null) {
            ReferenceCountUtil.release(req);
            ctx.close();
            return;
        }

        // 拷贝 body 到独立 byte[]，避免 ByteBuf 释放后插件读到无效内存
        byte[] body = new byte[req.content().readableBytes()];
        req.content().getBytes(req.content().readerIndex(), body);

        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, String> e : req.headers()) {
            headers.put(e.getKey(), e.getValue());
        }

        HttpRequest http = new HttpRequest(req.method().name(), req.uri(), headers, body);
        boolean keepAlive = HttpUtil.isKeepAlive(req);

        // 心跳报文：uri 为空或 "/"，或无请求头，或无请求体，任一命中即短路。
        // 不进业务线程池、不调用插件、不记录日志，直接返回空响应。
        if (isHeartbeat(http)) {
            ctx.writeAndFlush(toFullResponse(HttpResponse.ok(new byte[0]), keepAlive));
            return;
        }

        RequestContext request = buildRequestContext(ctx, req, http);
        String pluginName = plugin.getClass().getName();

        BIZ_POOL.submit(() -> {
            try {
                MDC.put("port", String.valueOf(ctx.channel().localAddress()));
                MDC.put("plugin", pluginName);
                MDC.put("remoteIp", request.remoteIp);
                MDC.put("method", http.method);
                MDC.put("uri", http.uri);

                HttpResponse response;
                try {
                    response = plugin.handle(http, request);
                } catch (Exception e) {
                    log.error("插件 handle 异常: method={}, uri={}, ip={}", http.method, http.uri, request.remoteIp, e);
                    response = HttpResponse.status(500, "ERR_INTERNAL: " + e.getClass().getSimpleName());
                }
                if (response == null) {
                    response = HttpResponse.ok(new byte[0]);
                }
                ctx.writeAndFlush(toFullResponse(response, keepAlive));
            } finally {
                MDC.clear();
            }
        });
    }

    /** 心跳判定：uri 为空或 "/"，或无请求头，或无请求体，任一命中即为心跳。 */
    private static boolean isHeartbeat(HttpRequest http) {
        return http.uri.isEmpty() || "/".equals(http.uri)
                || http.headers.isEmpty() || http.body.length == 0;
    }

    /**
     * 构造 RequestContext：真实 IP 按 XFF > X-Real-IP > 直连，端口/channelId 来自 TCP 连接。
     *
     * <h3>⚠️ 四层 nginx（stream）场景的已知限制（本次不处理）</h3>
     * <ul>
     *   <li>四层 nginx 纯 TCP 透传，HTTP 头不变：若客户端未写 XFF/X-Real-IP，这里取到的 remoteIp
     *       只是 nginx 的 IP（直连 IP），不是客户端真实 IP。</li>
     *   <li>若四层 nginx 开启了 {@code proxy_protocol on;}，TCP 首包会多出 PROXY 头（v1 文本 / v2 二进制），
     *       当前 pipeline 未配置 {@code HAProxyMessageDecoder}，HttpServerCodec 会把 PROXY 头当作 HTTP 请求解析而失败。</li>
     *   <li>后续如需支持：在确认开启 proxy_protocol 的端口的 pipeline 最前面加 HAProxyMessageDecoder，
     *       解析出的 sourceAddress 存入 channel attr，并在本方法中以最高优先级读取（PROXY > XFF > X-Real-IP > 直连）。</li>
     * </ul>
     * 七层 HTTP 反代不受影响：nginx 写入 X-Forwarded-For 后，本方法按既有优先级即可拿到真实客户端 IP。
     */
    private RequestContext buildRequestContext(ChannelHandlerContext ctx, FullHttpRequest req, HttpRequest http) {
        SocketAddress remote = ctx.channel().remoteAddress();
        String directIp = "";
        int remotePort = 0;
        if (remote instanceof InetSocketAddress) {
            InetSocketAddress inet = (InetSocketAddress) remote;
            directIp = inet.getAddress() != null ? inet.getAddress().getHostAddress() : "";
            remotePort = inet.getPort();
        }
        int localPort = ctx.channel().localAddress() instanceof InetSocketAddress
                ? ((InetSocketAddress) ctx.channel().localAddress()).getPort() : 0;
        String channelId = ctx.channel().id().asShortText();

        String realIp = firstXffIp(req.headers().get("X-Forwarded-For"));
        if (realIp.isEmpty()) {
            String xRealIp = req.headers().get("X-Real-IP");
            if (xRealIp != null && !xRealIp.trim().isEmpty()) realIp = xRealIp.trim();
        }
        if (realIp.isEmpty()) realIp = directIp;

        RequestContext request = new RequestContext(realIp, directIp, remotePort, localPort, channelId);
        request.method = http.method;
        request.url = http.path;
        return request;
    }

    /** 取 X-Forwarded-For 第一个 IP，去掉端口与空白 */
    private static String firstXffIp(String xff) {
        if (xff == null || xff.trim().isEmpty()) return "";
        String first = xff.split(",", 2)[0].trim();
        int colon = first.lastIndexOf(':');
        // IPv4:port 形式去掉端口；IPv6 不做处理（含多个冒号）
        if (colon > 0 && first.indexOf(':') == colon) first = first.substring(0, colon);
        return first;
    }

    /** 把插件的 HttpResponse 转成 FullHttpResponse，设置 Content-Length 与 keep-alive */
    private FullHttpResponse toFullResponse(HttpResponse response, boolean keepAlive) {
        HttpResponseStatus status;
        try {
            status = HttpResponseStatus.valueOf(response.statusCode);
        } catch (Exception e) {
            status = HttpResponseStatus.INTERNAL_SERVER_ERROR;
        }
        FullHttpResponse resp = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(response.body));

        for (Map.Entry<String, String> e : response.headers.entrySet()) {
            resp.headers().set(e.getKey(), e.getValue());
        }
        if (!resp.headers().contains(HttpHeaderNames.CONTENT_TYPE)) {
            resp.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/octet-stream");
        }
        resp.headers().set(HttpHeaderNames.CONTENT_LENGTH, response.body.length);

        if (keepAlive) {
            resp.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        } else {
            resp.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);
        }
        return resp;
    }
}
