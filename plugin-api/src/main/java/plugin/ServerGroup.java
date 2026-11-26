package plugin;

import java.util.List;

/** 后端服务器组：端口按名称绑定的转发目标集合。 */
public class ServerGroup {
    public long id;
    public String name;
    public String description;
    /** 组默认连接+读取超时（毫秒） */
    public long defaultTimeoutMs = 3000;
    public long createTime;
    public long updateTime;
    public List<ServerNode> nodes;
}
