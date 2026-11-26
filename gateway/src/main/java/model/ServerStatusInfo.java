package model;

// model/ServerStatusInfo.java Server状态信息模型
public class ServerStatusInfo {
    public long id;
    public int port;
    public boolean running;
    public long startTime;
    public long stopTime;
    public int restartCount;

    public Long configId;
    public String pluginName;
    public String channelId;
    public String classLoaderInfo;

    public int status = 1;
    public long createTime;
    public long updateTime;
}
