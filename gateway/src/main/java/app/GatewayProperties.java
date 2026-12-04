package app;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关外部化配置（对应 application.yml 的 gateway.* 节点）。
 */
@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {

    /** SQLite 数据库文件路径 */
    private String dbPath = "data/tcp_gateway.db";

    /** 插件 JAR 根目录：jarPath 为相对路径或纯文件名时基于此目录解析 */
    private String pluginDir = "plugins";

    /** 管理 API 访问令牌；空串表示关闭鉴权（便于本地调试） */
    private String adminToken = "";

    public String getDbPath() {
        return dbPath;
    }

    public void setDbPath(String dbPath) {
        this.dbPath = dbPath;
    }

    public String getPluginDir() {
        return pluginDir;
    }

    public void setPluginDir(String pluginDir) {
        this.pluginDir = pluginDir;
    }

    public String getAdminToken() {
        return adminToken;
    }

    public void setAdminToken(String adminToken) {
        this.adminToken = adminToken;
    }
}
