package netty;

import io.netty.util.AttributeKey;
import plugin.TcpPlugin;

//连接级隔离
public class PluginAttr {
    public static final AttributeKey<TcpPlugin> KEY = AttributeKey.valueOf("tcp_plugin");
}
