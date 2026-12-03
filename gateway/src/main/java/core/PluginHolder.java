package core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import plugin.PluginContext;
import plugin.TcpPlugin;

import java.util.concurrent.atomic.AtomicReference;

// 热更新核心
public class PluginHolder {

    private static final Logger log = LoggerFactory.getLogger(PluginHolder.class);

    private final AtomicReference<TcpPlugin> ref = new AtomicReference<>();
    private final AtomicReference<ClassLoader> loaderRef = new AtomicReference<>();
    private final AtomicReference<PluginContext> ctxRef = new AtomicReference<>();

    public PluginHolder(TcpPlugin plugin, ClassLoader classLoader, PluginContext ctx) {
        ref.set(plugin);
        loaderRef.set(classLoader);
        ctxRef.set(ctx);
    }

    // 获取插件（给连接使用）
    public TcpPlugin get() {
        return ref.get();
    }

    // 获取当前插件使用的 ClassLoader
    public ClassLoader getClassLoader() {
        return loaderRef.get();
    }

    // 获取转发上下文（v2）
    public PluginContext getContext() {
        return ctxRef.get();
    }

    public void setContext(PluginContext ctx) {
        ctxRef.set(ctx);
    }

    /**
     * 替换插件（热更新）。返回被替换下来的旧 ClassLoader，由调用方负责关闭，
     * 避免旧 ClassLoader 及其加载的类元数据 / JAR 文件句柄泄漏。
     */
    public ClassLoader swap(TcpPlugin newPlugin, ClassLoader newLoader) {
        ref.set(newPlugin);
        return loaderRef.getAndSet(newLoader);
    }

    /**
     * 清空插件引用并返回旧 ClassLoader，由调用方负责关闭。
     */
    public ClassLoader clearAndGetLoader() {
        ref.set(null);
        ctxRef.set(null);
        return loaderRef.getAndSet(null);
    }

    // 安全关闭 ClassLoader（忽略非 Closeable / 已关闭的情况）
    public static void closeQuietly(ClassLoader loader) {
        if (loader instanceof AutoCloseable) {
            try {
                ((AutoCloseable) loader).close();
            } catch (Exception e) {
                log.debug("关闭插件 ClassLoader 失败", e);
            }
        }
    }
}
