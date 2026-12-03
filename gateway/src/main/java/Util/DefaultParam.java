package Util;

public class DefaultParam {

    // ==================== Netty服务器配置 ====================
    public static final class NETTY {
        public static final int BOSS_THREADS = 1;                        // Boss线程数
        public static final int MAX_FRAME_LENGTH = 1024 * 1024 * 10;    // 最大 HTTP 请求体 10MB
    }

    // ==================== HTTP管理端配置 ====================
    public static final class HTTP_ADMIN {
        public static final int PORT = 9000;         // HTTP管理端口
        // ⭐ 仅绑定回环地址，避免管理 API 暴露到所有网口被远程 RCE/DoS
        public static final String BIND_ADDRESS = "127.0.0.1";
        // ⭐ 管理 API 访问令牌；非空时所有请求必须携带正确令牌，空串表示关闭鉴权（便于本地调试）
        public static final String ADMIN_TOKEN = "";
    }

    // ==================== HTTP API路径常量 ====================
    public static final class API_PATH {
        public static final String START = "/start";
        public static final String STOP = "/stop";
        public static final String UPDATE = "/update";
        public static final String LIST = "/list";
        public static final String PARAM_PORT = "port";
        // 服务器组管理（v2 转发）
        public static final String GROUP_ADD = "/group/add";
        public static final String GROUP_UPDATE = "/group/update";
        public static final String GROUP_DELETE = "/group/delete";
        public static final String GROUP_LIST = "/group/list";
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
        public static final int INACTIVE = 0;
        public static final int RUNNING = 1;
        public static final int STOPPED = 0;
    }

}
