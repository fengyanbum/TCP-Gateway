package Util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

public class JarFileTools {

    private static final Logger log = LoggerFactory.getLogger(JarFileTools.class);

    private static final boolean runInJar;
    private static String jarPath;

    static {
        String classPath = System.getProperty("java.class.path").split("[:;]")[0];
        runInJar = classPath.indexOf(".jar") > 0;
        if (runInJar) {
            log.debug("以 JAR 方式运行");
            File jarFile = new File(classPath);
            if (jarFile.isFile()) {
                jarFile = new File(jarFile.getAbsolutePath());
                jarPath = jarFile.getParent();
            } else {
                jarPath = classPath;
            }
        } else {
            log.debug("以 IDE 方式运行");
            jarPath = System.getProperty("user.dir");
            if (!jarPath.endsWith("target")) {
                jarPath = jarPath + "/target";
            }
        }
        log.info("jarPath: {}", jarPath);
    }

    /**
     * 将Jar包内文件复制到系统，调用{@link #copyFileJar2System(String, File)}
     *
     * @param insideFile     包内文件，resources目录相对路径
     * @param systemFilePath 系统内路径，推荐绝对路径
     * @return 成功/失败
     * @throws IOException
     * @throws ScriptException
     */
    public static boolean copyFileJar2System(String insideFile, String systemFilePath) throws IOException, ScriptException {
        File systemFile = new File(systemFilePath);
        if (systemFile.exists() && !systemFile.isFile()) {
            throw new ScriptException(" systemFilePath " + systemFilePath + " not a directory!");
        }
        return copyFileJar2System(insideFile, systemFile);
    }

    /**
     * 将Jar包内文件复制到系统
     *
     * @param insideFile 包内文件，resources目录相对路径
     * @param systemFile 系统内路径，推荐绝对路径
     * @return 成功/失败
     * @throws IOException
     * @throws ScriptException
     */
    public static boolean copyFileJar2System(String insideFile, File systemFile) throws IOException {

        InputStream in = getResource(insideFile);
        if (in == null) {
            throw new IOException("insideFile " + insideFile + " not exist!");
//            throw new ScriptException("insideFile " + insideFile + " not exist!");
        }

        OutputStream out = new FileOutputStream(systemFile);
        byte[] buffer = new byte[1024];
        int bytesRead;
        while ((bytesRead = in.read(buffer)) != -1) {
            out.write(buffer, 0, bytesRead);
        }
        in.close();
        out.close();
        return true;
    }

    public static String getJarPath() {
        return jarPath;
    }

    public static boolean writePropertiesFile(File popFile, Properties pop) throws IOException {
        Thread hook = new Thread(() -> {
            OutputStream out;
            try {
                out = new FileOutputStream(popFile);
                pop.store(out, null);
                out.close();
            } catch (Exception e) {
                log.error("写属性文件失败: {}", popFile, e);
            }
        });
        Runtime.getRuntime().addShutdownHook(hook);
        return false;
    }

    public static InputStream getResource(String resourcePath) {
        ClassLoader cl = JarFileTools.class.getClassLoader();
        log.debug("加载资源: {}", resourcePath);
        return cl.getResourceAsStream(resourcePath);
    }
}
