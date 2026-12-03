package plugin;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** 单次转发聚合后的结果，含 HTTP 风格状态码、响应头与响应体。 */
public class ForwardResult {
    /** 状态码：传输失败=503；传输成功时取后端响应状态行（状态行非法时降级给 resolveStatusCode） */
    public int statusCode;
    /** 后端响应头（大小写不敏感） */
    public final Map<String, String> headers;
    /** 选中目标的响应体（HTTP 转发时为已解析的 body），可能为空（无数据） */
    public byte[] body;
    /** 命中目标地址 "host:port" */
    public String target;
    /** 耗时（毫秒） */
    public long elapsedMs;
    /** statusCode 是否在成功段（由 TcpPlugin.isSuccess 判定） */
    public boolean success;

    public ForwardResult() {
        this.headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }

    public ForwardResult(int statusCode, byte[] body, String target, long elapsedMs, boolean success) {
        this(statusCode, body, null, target, elapsedMs, success);
    }

    public ForwardResult(int statusCode, byte[] body, Map<String, String> headers,
                         String target, long elapsedMs, boolean success) {
        this.statusCode = statusCode;
        this.body = body;
        this.headers = headers == null
                ? new TreeMap<>(String.CASE_INSENSITIVE_ORDER)
                : new TreeMap<>(String.CASE_INSENSITIVE_ORDER) {{ putAll(headers); }};
        this.target = target;
        this.elapsedMs = elapsedMs;
        this.success = success;
    }

    /** 大小写不敏感地取后端响应头 */
    public String header(String name) {
        return headers.get(name);
    }

    /** 不可修改的空响应头，供插件做默认判断 */
    public static Map<String, String> emptyHeaders() {
        return Collections.emptyMap();
    }
}
