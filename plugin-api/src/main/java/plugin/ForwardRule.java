package plugin;

import java.util.List;

/**
 * 转发规则（插件可见的纯 DTO，不含任何敏感信息）。
 * <p>
 * 由网关按 port + url（nginx 风格：精确优先、前导取最长）匹配后返回，
 * 插件自行决定：是否加密/加签、单目标还是多目标、聚合策略与超时。
 */
public class ForwardRule {
    public long id;
    public int port;
    public String receiveUrl;
    public MatchType matchType = MatchType.EXACT;
    public String targetUrl;

    /** 0=不启用 1=加密 2=解密 */
    public int encryptMode;
    /** 证书名称（对应 gw_certificate_info.cert_name，不区分加解密用途） */
    public String encryptCertName;
    /** 网关已解析好的证书编号；插件可直接 ctx.encrypt(certId,...) */
    public long encryptCertId;

    /** 0=不启用 1=加签 2=解签 */
    public int signMode;
    public String signCertName;
    public long signCertId;

    /** 多目标聚合策略（插件可无视，自行指定） */
    public ForwardStrategy strategy = ForwardStrategy.FIRST_RESPONSE;
    public long timeoutMs = 3000;

    /** 目标 server 列表：1 个=单目标，多个=可扇出聚合 */
    public List<ForwardTarget> targets;
}
