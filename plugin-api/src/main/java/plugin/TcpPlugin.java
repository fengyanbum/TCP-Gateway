package plugin;

import model.CertificateContext;

// plugin/TcpPlugin.java 插件开发需定义接口
public interface TcpPlugin {

    /**
     * 业务处理（必须实现）。
     *
     * @param http 网关解析好的 HTTP 请求（method / path / headers / body）
     * @param request 请求上下文：真实 IP（XFF > X-Real-IP > 直连）、端口、channelId 等。
     *                注意：若上游是四层 nginx 且客户端未写 XFF/X-Real-IP，remoteIp 会是 nginx 的 IP；
     *                四层 proxy_protocol 解析本次未实现，后续单独讨论。
     *
     * 处理模型（转发开启时）：
     *  - 对部分请求，可直接返回固定响应（无需转发）；
     *  - 对需要下发的请求：从 http.path 取 url → ctx.matchRule(url) 取规则 →
     *    按规则用 ctx.encrypt/sign 处理 → ctx.forward(rule, http, out) HTTP 转发 →
     *    对响应解密/解签 → 返回 HttpResponse。
     *
     * 网关只提供底层能力，所有决策由插件在此方法内完成。
     * 返回 null 表示不回包（网关将返回空 200）。
     */
    HttpResponse handle(HttpRequest http, RequestContext request) throws Exception;

    // ===== 密码学（可选，由端口开关控制是否调用） =====
    // 默认实现 = 网关托管的 CryptoService（统一接管加解密 / 加验签）。
    // 标准插件不覆写即"继承即用"；个性化插件可整方法覆写，自行实现（参数 ctx 仅含编号，无 password）。
    default boolean verify(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().verify(ctx.certId, msg);
    }

    default byte[] sign(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().sign(ctx.certId, msg);
    }

    default byte[] decrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().decrypt(ctx.certId, msg);
    }

    default byte[] encrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().encrypt(ctx.certId, msg);
    }

    // ===== 转发能力（新增） =====

    /**
     * 网关注入能力上下文。默认空实现；
     * 插件可保存引用，在 handle() 中调用 ctx.matchRule / ctx.forward / ctx.encrypt 等。
     */
    default void init(PluginContext ctx) {}

    /**
     * 将后端响应体映射为状态码（如 200 / 404 / 503）。
     * 仅当后端 HTTP 响应状态行无法解析时作为降级判定调用；传输层失败由网关置 503，不经过此方法。
     * 默认：非空 = 200，空 = 404。插件可覆写以解析业务状态码
     * （例如从响应体首部字段解析出 404 / 503）。
     */
    default int resolveStatusCode(byte[] body) {
        return (body != null && body.length > 0) ? 200 : 404;
    }

    /**
     * 判定状态码是否表示成功。默认 2xx（200~299）为成功。
     * 影响 FIRST_SUCCESS / FIRST_FAILURE 策略的成败归类。
     */
    default boolean isSuccess(int statusCode) {
        return statusCode >= 200 && statusCode < 300;
    }
}
