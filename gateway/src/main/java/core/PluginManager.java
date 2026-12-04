package core;

// core/PluginManager.java 插件加载
import model.PortConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import plugin.TcpPlugin;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;

public class PluginManager {

    private static final Logger log = LoggerFactory.getLogger(PluginManager.class);

    private final PluginPathResolver pathResolver;

    public PluginManager(PluginPathResolver pathResolver) {
        this.pathResolver = pathResolver;
    }

    public LoadedPlugin load(PortConfig config) throws Exception {

        Path jarPath = pathResolver.resolve(config.jarPath);

        // 0) 加载前按 PLUGIN_GUIDE.md §2.3 四条铁律静态校验 JAR；
        //    不通过直接拒绝，避免运行期出现契约类冲突 / ClassNotFound / 日志多 binding
        PluginJarValidator.ValidationResult validation =
                PluginJarValidator.validate(jarPath.toFile(), this.getClass().getClassLoader());
        if (!validation.isPassed()) {
            String reason = "插件 JAR 校验未通过，拒绝加载: " + jarPath
                    + System.lineSeparator() + "  - " + String.join(System.lineSeparator() + "  - ",
                    validation.getViolations());
            log.error(reason);
            throw new IllegalArgumentException(reason);
        }
        log.info("插件 JAR 校验通过: {}", jarPath);

        URLClassLoader loader = new URLClassLoader(
                new URL[]{jarPath.toUri().toURL()},
                this.getClass().getClassLoader()
        );

        Class<?> clazz = loader.loadClass(config.className);
        Object obj = clazz.getDeclaredConstructor().newInstance();

        if (!(obj instanceof TcpPlugin)) {
            throw new RuntimeException("插件未实现 TcpPlugin");
        }

        return new LoadedPlugin((TcpPlugin) obj, loader);
    }

    public static class LoadedPlugin {
        public TcpPlugin plugin;
        public ClassLoader classLoader;

        public LoadedPlugin(TcpPlugin p, ClassLoader cl) {
            this.plugin = p;
            this.classLoader = cl;
        }
    }
}
