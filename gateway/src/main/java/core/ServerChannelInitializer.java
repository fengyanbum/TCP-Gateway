package core;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import Util.DefaultParam;
import model.PortConfig;
import netty.PluginAttr;
import netty.handler.HttpServerHandler;
import plugin.PluginContext;
import plugin.TcpPlugin;

/**
 * 标准 HTTP 服务器 pipeline 初始化器。
 * <p>
 * 每条连接建立时执行：绑定插件与转发上下文到 channel attr，然后装配 HTTP 编解码与业务 handler。
 * </p>
 */
public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final PortConfig config;
    private final PluginHolder holder;
    private final PluginContext ctx;

    public ServerChannelInitializer(PortConfig config, PluginHolder holder, PluginContext ctx) {
        this.config = config;
        this.holder = holder;
        this.ctx = ctx;
    }

    /**
     * 每条连接建立时装配 pipeline（HTTP 编解码 + 业务 handler）。
     *
     * <h3>⚠️ 四层 nginx proxy_protocol 未处理（后续单独讨论）</h3>
     * 当前 pipeline 直接从 {@code HttpServerCodec} 开始。若上游四层 nginx 开启了
     * {@code proxy_protocol on;}，TCP 首包会多出 PROXY 头（v1/v2），HttpServerCodec 会按 HTTP 解析而失败。
     * 后续支持时：需在确认开启 proxy_protocol 的端口上，把 {@code HAProxyMessageDecoder}
     * 放在本 pipeline 最前面，并将解析出的 sourceAddress 存入 channel attr 供
     * {@code HttpServerHandler.buildRequestContext} 以最高优先级读取。
     */
    @Override
    protected void initChannel(SocketChannel ch) {
        // 连接级隔离：每条连接绑定当前插件与转发上下文
        TcpPlugin plugin = holder.get();
        ch.attr(PluginAttr.KEY).set(plugin);
        ch.attr(PluginAttr.KEY_CTX).set(ctx);

        ch.pipeline()
                .addLast(new HttpServerCodec())
                .addLast(new HttpObjectAggregator(DefaultParam.NETTY.MAX_FRAME_LENGTH)) // 聚合完整请求
                .addLast(new HttpServerHandler());
    }
}
