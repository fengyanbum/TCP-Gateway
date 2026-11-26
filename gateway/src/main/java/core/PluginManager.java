package core;

// core/PluginManager.java 插件加载
import model.PortConfig;
import plugin.TcpPlugin;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;

public class PluginManager {

    public LoadedPlugin load(PortConfig config) throws Exception {

        URLClassLoader loader = new URLClassLoader(
                new URL[]{new File(config.jarPath).toURI().toURL()},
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
