package plugin;

/** 服务器组内的单个后端节点。 */
public class ServerNode {
    public long id;
    public long groupId;
    public String host;
    public int port;
    /** 该节点独立连接+读取超时（毫秒），0 表示用组/端口默认 */
    public long timeoutMs;
    /** 预留：权重（本期未使用） */
    public int weight = 1;
    public int seq;
}
