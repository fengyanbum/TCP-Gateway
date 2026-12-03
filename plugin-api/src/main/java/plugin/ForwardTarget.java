package plugin;

/** 转发目标（单台后端 server）。 */
public class ForwardTarget {
    public long id;
    public String host;
    public int port;
    public int seq;
    public int weight = 1;

    public ForwardTarget() {}

    public ForwardTarget(String host, int port) {
        this.host = host;
        this.port = port;
    }
}
