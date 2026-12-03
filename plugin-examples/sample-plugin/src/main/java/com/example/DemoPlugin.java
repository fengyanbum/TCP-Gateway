package com.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import plugin.ForwardResult;
import plugin.ForwardRule;
import plugin.ForwardStrategy;
import plugin.HttpRequest;
import plugin.HttpResponse;
import plugin.PluginContext;
import plugin.RequestContext;
import plugin.TcpPlugin;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 示例插件（标准 HTTP 版）：演示插件如何独立完成全部业务决策。
 * <p>
 * 网关已用 HttpServerCodec + HttpObjectAggregator 解析 HTTP，插件收到 {@link HttpRequest} DTO：
 * </p>
 * <ul>
 *   <li>{@code GET /ping} → 本地 PONG（不转发）</li>
 *   <li>{@code GET /routes} → 列出当前端口全部规则</li>
 *   <li>{@code GET /stats} → 输出成功/失败/平均耗时</li>
 *   <li>{@code POST /api/query} → 匹配规则 → 加签/加密 → 转发 → 验签/解密 → HTTP 响应</li>
 * </ul>
 * <p>
 * 真实客户端 IP 由网关按 X-Forwarded-For > X-Real-IP > 直连解析，见 {@code RequestContext.remoteIp}。
 * 网关只提供底层能力，socket 操作全在网关侧。
 * </p>
 */
public class DemoPlugin implements TcpPlugin {

    private static final Logger log = LoggerFactory.getLogger(DemoPlugin.class);

    private static final HttpResponse PONG = HttpResponse.ok("PONG");
    private static final HttpResponse ERR_NO_ROUTE = HttpResponse.status(404, "ERR_NO_ROUTE");
    private static final HttpResponse ERR_SIGN = HttpResponse.status(502, "ERR_SIGN");

    private transient PluginContext ctx;

    private final AtomicLong successCount = new AtomicLong();
    private final AtomicLong failCount = new AtomicLong();
    private final AtomicLong totalElapsedMs = new AtomicLong();

    @Override
    public void init(PluginContext ctx) {
        this.ctx = ctx;
    }

    @Override
    public HttpResponse handle(HttpRequest http, RequestContext request) throws Exception {
        // 把网关预填的 method/url 按需覆盖；示例直接用 path 作为路由 url
        request.method = http.method;
        request.url = http.path;
        request.attributes.put("query", http.query);

        log.debug("请求: method={}, path={}, from={} (direct={}), query={}",
                http.method, http.path, request.remoteIp, request.directIp, http.query);

        // 1) 本地短路
        if ("GET".equalsIgnoreCase(http.method) && "/ping".equalsIgnoreCase(http.path)) return PONG;
        if ("GET".equalsIgnoreCase(http.method) && "/routes".equalsIgnoreCase(http.path)) return renderRoutes();
        if ("GET".equalsIgnoreCase(http.method) && "/stats".equalsIgnoreCase(http.path)) return renderStats();

        // 2) 规则匹配
        ForwardRule rule = ctx.matchRule(http.path);
        if (rule == null || rule.targets == null || rule.targets.isEmpty()) {
            failCount.incrementAndGet();
            return ERR_NO_ROUTE;
        }

        long start = System.currentTimeMillis();
        try {
            // 3) 请求安全处理：先加签再加密
            byte[] out = applyRequestSecurity(rule, http.body);

            // 4) HTTP 转发（网关构造完整请求：method/headers 透传，path 按 targetUrl 改写）
            ForwardResult result = ctx.forward(rule, http, out);

            // 5) 失败降级：多目标时 FIRST_SUCCESS 重试
            if (isFailed(result) && rule.targets.size() > 1) {
                log.warn("转发失败，降级重试: url={}, status={}, targets={}",
                        http.path, result == null ? 0 : result.statusCode, rule.targets.size());
                result = ctx.forward(rule, http, out, ForwardStrategy.FIRST_SUCCESS, rule.timeoutMs);
            }

            byte[] body = result == null ? null : result.body;
            if (body == null || body.length == 0) {
                record(false, start);
                return HttpResponse.ok(new byte[0]);
            }

            // 6) 响应安全处理：先验签再解密
            if (rule.signMode == 2 && rule.signCertId > 0 && !ctx.verify(rule.signCertId, body)) {
                record(false, start);
                return ERR_SIGN;
            }
            if (rule.encryptMode == 2 && rule.encryptCertId > 0) {
                body = ctx.decrypt(rule.encryptCertId, body);
            }

            record(true, start);
            HttpResponse response = HttpResponse.ok(body);
            if (result != null && result.headers != null) {
                for (Map.Entry<String, String> e : result.headers.entrySet()) {
                    if (copyHeader(e.getKey())) response.headers.put(e.getKey(), e.getValue());
                }
            }
            return response.withHeader("X-Gateway-Rule", String.valueOf(rule.id));
        } catch (Exception e) {
            record(false, start);
            log.warn("处理失败: path={}, ip={}", http.path, request.remoteIp, e);
            return HttpResponse.status(500, "ERR_INTERNAL: " + e.getClass().getSimpleName());
        }
    }

    @Override
    public int resolveStatusCode(byte[] body) {
        if (body != null && body.length >= 4) {
            char c0 = (char) body[0], c1 = (char) body[1], c2 = (char) body[2];
            char sep = (char) body[3];
            if (isDigit(c0) && isDigit(c1) && isDigit(c2) && (sep == '|' || sep == ':' || sep == ' ')) {
                return (c0 - '0') * 100 + (c1 - '0') * 10 + (c2 - '0');
            }
        }
        return TcpPlugin.super.resolveStatusCode(body);
    }

    @Override
    public boolean isSuccess(int statusCode) {
        return (statusCode >= 200 && statusCode < 300) || statusCode == 0;
    }

    private byte[] applyRequestSecurity(ForwardRule rule, byte[] payload) throws Exception {
        byte[] out = payload;
        if (rule.signMode == 1 && rule.signCertId > 0) out = ctx.sign(rule.signCertId, out);
        if (rule.encryptMode == 1 && rule.encryptCertId > 0) out = ctx.encrypt(rule.encryptCertId, out);
        return out;
    }

    private boolean isFailed(ForwardResult r) {
        return r == null || !r.success;
    }

    /** 只回传后端的安全响应头；逐跳头与长度头由网关重新计算。 */
    private static boolean copyHeader(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        return !"content-length".equals(n) && !"connection".equals(n)
                && !"transfer-encoding".equals(n) && !"keep-alive".equals(n)
                && !"te".equals(n) && !"trailer".equals(n) && !"upgrade".equals(n);
    }

    private void record(boolean success, long start) {
        totalElapsedMs.addAndGet(System.currentTimeMillis() - start);
        if (success) successCount.incrementAndGet();
        else failCount.incrementAndGet();
    }

    private HttpResponse renderStats() {
        long ok = successCount.get();
        long fail = failCount.get();
        long avg = ok + fail == 0 ? 0 : totalElapsedMs.get() / (ok + fail);
        return HttpResponse.ok(String.format(Locale.ROOT, "STATS ok=%d fail=%d avg_ms=%d", ok, fail, avg));
    }

    private HttpResponse renderRoutes() {
        List<ForwardRule> rules = ctx.listRules();
        List<String> lines = new ArrayList<>();
        lines.add("ROUTES count=" + rules.size());
        for (ForwardRule r : rules) {
            int targets = r.targets == null ? 0 : r.targets.size();
            lines.add(String.format(Locale.ROOT, "%s[%s] targets=%d strategy=%s timeout=%d",
                    r.receiveUrl, r.matchType, targets, r.strategy, r.timeoutMs));
        }
        return HttpResponse.ok(String.join("\n", lines));
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
