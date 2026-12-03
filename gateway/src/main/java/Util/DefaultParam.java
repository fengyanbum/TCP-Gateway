package Util;

public class DefaultParam {

    // ==================== Netty服务器配置 ====================
    public static final class NETTY {
        public static final int MAX_FRAME_LENGTH = 1024 * 1024 * 10;    // 最大 HTTP 请求体 10MB
    }

    // ==================== HTTP响应码 ====================
    public static final class HTTP_CODE {
        public static final int SUCCESS = 0;
        public static final int ERROR = -1;
    }

    // ==================== Channel AttributeKey ====================
    public static final class CHANNEL_ATTR {
        public static final String TCP_PLUGIN = "tcp_plugin";
        public static final String PLUGIN_CONTEXT = "plugin_context";
    }

    // ==================== 状态常量 ====================
    public static final class STATUS {
        public static final int ACTIVE = 1;
    }

}
