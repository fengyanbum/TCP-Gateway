package model;

// model/ServerInstance.java  服务属性
import core.PluginHolder;
import io.netty.channel.Channel;
import netty.TcpServer;
import plugin.TcpPlugin;

public class ServerInstance {

    // 端口
    public int port;

    // 配置（DB读取的那份）
    public PortConfig config;

    // Netty Server
    public TcpServer server;

    // 插件实例
    public TcpPlugin plugin;

    // 插件 ClassLoader（卸载关键）
    public ClassLoader classLoader;

    // Netty Channel（可选）
    public Channel channel;

    // 状态
    public volatile boolean running = false;

    // 启动时间
    public long startTime;

    public PluginHolder holder;


}
