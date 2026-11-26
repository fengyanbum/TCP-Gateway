package plugin;

/**
 * CryptoService 持有器（全局单例）。
 * <p>
 * 网关在 Bootstrap 启动时 setInstance 注册实现；
 * TcpPlugin 默认方法与 PluginContextImpl 经 getInstance() 取得同一实例。
 * 因插件经 parent classloader 共享网关类，运行时取到即网关注册的同一实现。
 */
public final class CryptoServiceRegistry {

    private static volatile CryptoService instance;

    private CryptoServiceRegistry() {}

    public static void setInstance(CryptoService service) {
        if (service == null) {
            throw new IllegalArgumentException("CryptoService 不可为 null");
        }
        instance = service;
    }

    public static CryptoService getInstance() {
        CryptoService s = instance;
        if (s == null) {
            throw new IllegalStateException("CryptoService 尚未初始化（Bootstrap 未注册）");
        }
        return s;
    }

    /** 仅供测试 / 优雅关闭使用 */
    public static void clear() {
        instance = null;
    }
}
