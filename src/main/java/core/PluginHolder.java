package core;

import plugin.TcpPlugin;

import java.util.concurrent.atomic.AtomicReference;

// 热更新核心
public class PluginHolder {

    private final AtomicReference<TcpPlugin> ref = new AtomicReference<>();

    public PluginHolder(TcpPlugin plugin) {
        ref.set(plugin);
    }

    // 获取插件（给连接使用）
    public TcpPlugin get() {
        return ref.get();
    }

    // 替换插件（热更新）
    public void set(TcpPlugin plugin) {
        ref.set(plugin);
    }
}
