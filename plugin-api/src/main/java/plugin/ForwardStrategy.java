package plugin;

/**
 * 多目标转发结果聚合策略。
 * 成败不再按传输层（连上+非空），而按状态码（见 TcpPlugin.resolveStatusCode / isSuccess）。
 */
public enum ForwardStrategy {
    /** 首个响应：最早到达的结果（成败皆可），符合条件后立即短路取消其余连接 */
    FIRST_RESPONSE,
    /** 最后响应：必须等所有目标完成或超时，取最晚到达的结果（成败皆可），不短路 */
    LAST_RESPONSE,
    /** 首个成功：状态码属于成功段（默认 2xx）中最早到达的 */
    FIRST_SUCCESS,
    /** 首个失败：状态码属于失败段（默认 4xx/5xx 或传输 503）中最早到达的 */
    FIRST_FAILURE;

    /**
     * 由端口配置中的整型 code 解析策略。
     * 1=FIRST_RESPONSE 2=LAST_RESPONSE 3=FIRST_SUCCESS 4=FIRST_FAILURE，
     * 其它/非法值回退到 FIRST_RESPONSE。
     */
    public static ForwardStrategy fromCode(int code) {
        switch (code) {
            case 1:
                return FIRST_RESPONSE;
            case 2:
                return LAST_RESPONSE;
            case 3:
                return FIRST_SUCCESS;
            case 4:
                return FIRST_FAILURE;
            default:
                return FIRST_RESPONSE;
        }
    }
}
