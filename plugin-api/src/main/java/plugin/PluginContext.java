package plugin;

import java.util.List;

/**
 * 网关注入给插件的能力上下文（纯底层能力，不做业务决策）。
 * <p>
 * 由网关在插件加载 / 热更新时通过 TcpPlugin.init(this) 注入。
 * 网关只负责：查规则、HTTP 收发、加解密/加验签、证书解析；
 * 插件在 handle() 内自行解析 url、匹配规则、决定加密加签与转发策略。
 */
public interface PluginContext {

    // ===== 规则查询（nginx 风格：精确优先，前导匹配取最长前缀）=====

    /**
     * 按当前端口与请求 url 匹配一条转发规则。
     *
     * @param url 插件从报文解析出的接收 url
     * @return 命中的规则（含 targets / 证书编号），无匹配返回 null
     */
    ForwardRule matchRule(String url);

    /** 列出当前端口的全部启用规则（插件可自行缓存/做复杂匹配） */
    List<ForwardRule> listRules();

    // ===== 转发能力（纯 IO，插件决定目标与策略）=====

    /**
     * HTTP 转发：由网关统一构造并解析完整 HTTP 报文。
     * <ul>
     *   <li>method、query、headers 从 {@code req} 透传（逐跳头与 Host/Content-Length 除外）；</li>
     *   <li>path 按 {@code rule.targetUrl} 改写：把 {@code rule.receiveUrl} 前缀替换为 targetUrl，query 原样保留；</li>
     *   <li>{@code payload} 作为 HTTP request body，Content-Length 由网关按处理后的字节数设置；</li>
     *   <li>Host 头设为实际目标 host:port，Connection 设为 close 以便按 EOF 读取完整响应；</li>
     *   <li>后端返回完整 HTTP 响应时，网关解析 status line / headers / body，
     *       ForwardResult.statusCode 取后端 HTTP 状态码，headers 携带后端响应头。</li>
     * </ul>
     * 规则为空或无目标时返回 503；策略与超时取规则配置。
     */
    ForwardResult forward(ForwardRule rule, HttpRequest req, byte[] payload);

    /**
     * HTTP 转发：同上，但显式指定策略与超时，用于失败降级等非规则默认配置的场景。
     */
    ForwardResult forward(ForwardRule rule, HttpRequest req, byte[] payload,
                          ForwardStrategy strategy, long timeoutMs);

    // ===== 证书解析 =====

    /** 证书名称 → 编号（供 ctx.encrypt/decrypt/sign/verify 使用）；不存在返回 0 */
    long resolveCertId(String certName);

    // ===== 托管加解密 / 加验签（按编号，网关自动读证书并调设备）=====

    byte[] sign(long certId, byte[] msg) throws Exception;
    byte[] decrypt(long certId, byte[] msg) throws Exception;
    byte[] encrypt(long certId, byte[] msg) throws Exception;
    boolean verify(long certId, byte[] msg) throws Exception;
}
