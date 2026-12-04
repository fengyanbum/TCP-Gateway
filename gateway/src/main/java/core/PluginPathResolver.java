package core;

import app.GatewayProperties;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 插件 JAR 路径标准化：
 * <ul>
 *   <li>绝对路径：原样使用（兼容既有部署）；</li>
 *   <li>相对路径 / 纯文件名：基于 {@code gateway.plugin-dir} 解析；</li>
 *   <li>统一校验文件存在、是普通文件、后缀为 .jar（忽略大小写）。</li>
 * </ul>
 * 解析后的 Path 供 JAR 校验与 URLClassLoader 共用，避免各处路径不一致。
 */
public class PluginPathResolver {

    private final Path pluginDir;

    public PluginPathResolver(GatewayProperties properties) {
        String dir = properties.getPluginDir();
        if (dir == null || dir.trim().isEmpty()) {
            dir = "plugins";
        }
        this.pluginDir = Paths.get(dir.trim()).toAbsolutePath().normalize();
    }

    public Path resolve(String jarPath) {
        if (jarPath == null || jarPath.trim().isEmpty()) {
            throw new IllegalArgumentException("jarPath 不能为空");
        }
        Path path = Paths.get(jarPath.trim());
        if (!path.isAbsolute()) {
            path = pluginDir.resolve(path);
        }
        path = path.normalize();

        String name = path.getFileName() == null ? "" : path.getFileName().toString();
        if (!name.toLowerCase().endsWith(".jar")) {
            throw new IllegalArgumentException("插件文件必须是 .jar: " + jarPath);
        }
        if (!java.nio.file.Files.isRegularFile(path)) {
            throw new IllegalArgumentException("插件 JAR 不存在: " + path);
        }
        return path;
    }

    /** 供日志展示的标准化路径字符串 */
    public String display(String jarPath) {
        return resolve(jarPath).toString();
    }

    public Path getPluginDir() {
        return pluginDir;
    }
}
