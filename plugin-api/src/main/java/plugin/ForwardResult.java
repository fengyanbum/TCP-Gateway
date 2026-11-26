package plugin;

/** 单次转发聚合后的结果，含 HTTP 风格状态码与响应体。 */
public class ForwardResult {
    /** 状态码：传输失败=503；传输成功时取插件 resolveStatusCode 的结果 */
    public int statusCode;
    /** 选中目标的响应体，可能为空（无数据） */
    public byte[] body;
    /** 命中目标地址 "host:port" */
    public String target;
    /** 耗时（毫秒） */
    public long elapsedMs;
    /** statusCode 是否在成功段（由 TcpPlugin.isSuccess 判定） */
    public boolean success;

    public ForwardResult() {}

    public ForwardResult(int statusCode, byte[] body, String target, long elapsedMs, boolean success) {
        this.statusCode = statusCode;
        this.body = body;
        this.target = target;
        this.elapsedMs = elapsedMs;
        this.success = success;
    }
}
