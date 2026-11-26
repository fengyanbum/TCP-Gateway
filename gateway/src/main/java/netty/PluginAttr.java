package netty;

import io.netty.util.AttributeKey;
import plugin.PluginContext;
import plugin.TcpPlugin;
import Util.DefaultParam;

//连接级隔离
public class PluginAttr {
    public static final AttributeKey<TcpPlugin> KEY = AttributeKey.valueOf(DefaultParam.CHANNEL_ATTR.TCP_PLUGIN);
    // v2：转发上下文
    public static final AttributeKey<PluginContext> KEY_CTX = AttributeKey.valueOf(DefaultParam.CHANNEL_ATTR.PLUGIN_CONTEXT);
}
