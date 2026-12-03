package plugin;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HTTP 响应 DTO：插件 handle() 返回，网关转换为 FullHttpResponse 写出。
 * <p>
 * plugin-api 零依赖，不引入 Netty；网关负责设置 Content-Length 与 Connection 头。
 * </p>
 */
public class HttpResponse {

    public final int statusCode;
    public final Map<String, String> headers = new LinkedHashMap<>();
    public final byte[] body;

    public HttpResponse(int statusCode, byte[] body) {
        this.statusCode = statusCode;
        this.body = body == null ? new byte[0] : body;
    }

    /** 200 响应 */
    public static HttpResponse ok(byte[] body) {
        return new HttpResponse(200, body);
    }

    /** 200 文本响应（UTF-8） */
    public static HttpResponse ok(String text) {
        return ok(text == null ? new byte[0] : text.getBytes(StandardCharsets.UTF_8));
    }

    /** 指定状态码响应 */
    public static HttpResponse status(int code, byte[] body) {
        return new HttpResponse(code, body);
    }

    /** 指定状态码文本响应（UTF-8） */
    public static HttpResponse status(int code, String text) {
        return status(code, text == null ? new byte[0] : text.getBytes(StandardCharsets.UTF_8));
    }

    /** 链式添加响应头 */
    public HttpResponse withHeader(String name, String value) {
        headers.put(name, value);
        return this;
    }
}
