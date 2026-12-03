package plugin;

import java.nio.charset.Charset;
import java.util.Map;
import java.util.TreeMap;

/**
 * HTTP 请求 DTO：网关用 HttpServerCodec + HttpObjectAggregator 解析后构造，传给插件。
 * <p>
 * plugin-api 保持零依赖（不引入 Netty），因此这里用普通 DTO 表达 FullHttpRequest 的关键信息。
 * 每次请求新建实例，body 是网关从 ByteBuf 拷贝出的独立字节数组，插件可安全持有。
 * </p>
 */
public class HttpRequest {

    /** 请求方法：GET / POST / PUT / DELETE 等 */
    public final String method;
    /** 完整 URI（含 query），如 /api/query?id=1 */
    public final String uri;
    /** 不含 query 的路径，如 /api/query */
    public final String path;
    /** query 原始串（不含 ?），无 query 时为空串 */
    public final String query;
    /** 请求头（大小写不敏感） */
    public final Map<String, String> headers;
    /** 请求体字节（无 body 时为空数组） */
    public final byte[] body;

    public HttpRequest(String method, String uri, Map<String, String> headers, byte[] body) {
        this.method = method == null ? "" : method;
        this.uri = uri == null ? "" : uri;
        int q = this.uri.indexOf('?');
        this.path = q < 0 ? this.uri : this.uri.substring(0, q);
        this.query = q < 0 ? "" : this.uri.substring(q + 1);
        this.headers = headers == null
                ? new TreeMap<>(String.CASE_INSENSITIVE_ORDER)
                : new TreeMap<>(String.CASE_INSENSITIVE_ORDER) {{ putAll(headers); }};
        this.body = body == null ? new byte[0] : body;
    }

    /** 大小写不敏感地取请求头 */
    public String header(String name) {
        return headers.get(name);
    }

    /** 按指定字符集把 body 解码为字符串 */
    public String bodyText(Charset charset) {
        return new String(body, charset);
    }
}
