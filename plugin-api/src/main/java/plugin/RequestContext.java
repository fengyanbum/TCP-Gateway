package plugin;

import java.util.HashMap;
import java.util.Map;

/**
 * 请求上下文：网关在调用 {@link TcpPlugin#handle(HttpRequest, RequestContext)} 前构造，
 * 携带连接级与来源信息，供插件按真实 IP / 端口做业务决策。
 * <p>
 * 每次请求新建实例，不跨请求复用；插件可把解析结果写回本对象供后续逻辑读取。
 * </p>
 *
 * <h3>字段来源与限制</h3>
 * <ul>
 *   <li>{@link #remoteIp}：网关按 <b>X-Forwarded-For（第一个 IP） &gt; X-Real-IP &gt; TCP 直连 remoteAddress</b>
 *       的优先级解析（不做反向 DNS）。七层 nginx 反代场景取真实客户端 IP。</li>
 *   <li>{@link #directIp}：TCP 直连对端 IP（nginx 地址），便于与真实 IP 对比。</li>
 *   <li>{@link #remoteMac}：<b>可选</b>。TCP 不携带对端 MAC，网关不查询，默认空串；
 *       业务需要时由客户端在 HTTP 头/报文携带，插件解析后写回。</li>
 *   <li>{@link #method} / {@link #url}：网关已从 HttpRequest 预填，插件可覆盖。</li>
 * </ul>
 */
public class RequestContext {

    /** 真实客户端 IP：XFF > X-Real-IP > 直连；获取失败为空串 */
    public final String remoteIp;
    /** TCP 直连对端 IP（如 nginx 地址） */
    public final String directIp;
    /** 客户端端口：优先取 XFF 对应端口无法获得时用直连端口 */
    public final int remotePort;
    /** 网关本地监听端口 */
    public final int localPort;
    /** Netty channel id */
    public final String channelId;
    /** 可选 MAC，网关默认空串 */
    public String remoteMac;

    /** 网关从 HttpRequest 预填；插件可覆盖 */
    public String method;
    /** 网关从 HttpRequest 预填；插件可覆盖 */
    public String url;

    /** 插件自定义属性，随请求生命周期存在 */
    public final Map<String, Object> attributes = new HashMap<>();

    public RequestContext(String remoteIp, String directIp, int remotePort, int localPort, String channelId) {
        this.remoteIp = remoteIp == null ? "" : remoteIp;
        this.directIp = directIp == null ? "" : directIp;
        this.remotePort = remotePort;
        this.localPort = localPort;
        this.channelId = channelId == null ? "" : channelId;
        this.remoteMac = "";
    }
}
