package plugin;

/** 转发规则的 URL 匹配方式（nginx 风格）。 */
public enum MatchType {
    /** 精确匹配：receiveUrl 与请求 url 完全相等，优先级最高 */
    EXACT(0),
    /** 前导匹配：请求 url 以 receiveUrl 开头；多条命中时取最长前缀 */
    PREFIX(1);

    public final int code;

    MatchType(int code) {
        this.code = code;
    }

    public static MatchType fromCode(int code) {
        return code == 1 ? PREFIX : EXACT;
    }
}
