package core;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * 插件 JAR 加载前静态校验（对应 PLUGIN_GUIDE.md §2.3 四条铁律）。
 * <p>
 * 校验在 {@link PluginManager#load(model.PortConfig)} 创建 URLClassLoader 之前执行，
 * 任一条不通过即拒绝加载，避免运行期出现契约类冲突、ClassNotFound 或日志多 binding。
 * </p>
 * <ol>
 *   <li>禁止把 plugin-api（plugin/* 与 model/CertificateContext）打进插件 JAR；</li>
 *   <li>插件引用的第三方类必须能在 JAR 内或网关 classpath 找到（依赖必须 fat-jar）；</li>
 *   <li>禁止改写契约类包名（ JAR 内出现契约类同名类但不在约定包下）；</li>
 *   <li>禁止把 slf4j-api 与任何日志实现/binding 打进插件 JAR。</li>
 * </ol>
 */
public final class PluginJarValidator {

    /** 契约类简单名（用于检出"改包名"的副本） */
    private static final Set<String> CONTRACT_SIMPLE_NAMES = new HashSet<>(Arrays.asList(
            "TcpPlugin", "PluginContext", "ForwardResult", "ForwardRule", "ForwardTarget",
            "ForwardStrategy", "MatchType", "CryptoService", "CryptoServiceRegistry", "CertificateContext"));

    /** 允许由网关父类加载器提供的契约类前缀 */
    private static final String CONTRACT_PACKAGE = "plugin.";
    private static final String CONTRACT_MODEL_CLASS = "model.CertificateContext";

    /** JDK 类前缀，无需打包 */
    private static final String[] JDK_PREFIXES = {
            "java.", "javax.", "jdk.", "sun.", "com.sun.", "org.w3c.dom.", "org.xml.sax.", "org.ietf.jgss."
    };

    /** 日志 API / 实现在插件 JAR 中一律禁止（由网关 classpath 提供） */
    private static final String[] FORBIDDEN_LOG_PREFIXES = {
            "org/slf4j/",
            "ch/qos/logback/",
            "org/apache/log4j/",
            "org/apache/logging/log4j/"
    };

    /** 日志 binding 服务文件 */
    private static final Set<String> FORBIDDEN_LOG_RESOURCES = new HashSet<>(Arrays.asList(
            "META-INF/services/org.slf4j.spi.SLF4JServiceProvider",
            "META-INF/services/org.apache.logging.log4j.spi.Provider"
    ));

    /** 单次校验最多列出的依赖缺失条目，避免错误信息爆炸 */
    private static final int MAX_VIOLATIONS = 30;

    private PluginJarValidator() {
    }

    /** 校验结果：passed 为 true 表示四条铁律全部满足。 */
    public static final class ValidationResult {
        private final List<String> violations = new ArrayList<>();

        public boolean isPassed() {
            return violations.isEmpty();
        }

        public List<String> getViolations() {
            return Collections.unmodifiableList(violations);
        }

        void add(String violation) {
            if (violations.size() < MAX_VIOLATIONS) {
                violations.add(violation);
            }
        }

        int size() {
            return violations.size();
        }
    }

    /**
     * 对 JAR 执行四条铁律校验。
     *
     * @param jarFile 插件 JAR 文件
     * @param parent  网关类加载器（插件 URLClassLoader 的父加载器），用于判断依赖是否由网关提供
     */
    public static ValidationResult validate(File jarFile, ClassLoader parent) {
        ValidationResult result = new ValidationResult();

        if (jarFile == null || !jarFile.isFile()) {
            result.add("插件 JAR 文件不存在或不是普通文件: " + (jarFile == null ? "null" : jarFile.getPath()));
            return result;
        }

        try (JarFile jar = new JarFile(jarFile)) {
            List<String> classEntries = new ArrayList<>();
            Set<String> classEntryNames = new HashSet<>();
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String name = entry.getName();

                // 铁律 4：日志实现/binding 禁止入包
                checkLoggingForbidden(name, result);

                if (name.endsWith(".class") && !name.equals("module-info.class")) {
                    classEntries.add(name);
                    classEntryNames.add(name.substring(0, name.length() - 6).replace('/', '.'));
                }
            }

            // 铁律 1 & 3：契约类不得打进插件，也不得改包名
            for (String entry : classEntries) {
                checkContractEntry(entry, result);
            }

            // 铁律 2：引用的类必须在 JAR 内或网关 classpath 可解析
            for (String entry : classEntries) {
                checkDependencies(jar, entry, classEntryNames, parent, result);
            }
        } catch (IOException e) {
            result.add("无法读取插件 JAR: " + e.getMessage());
        }
        return result;
    }

    /** 铁律 4：禁止 slf4j-api 与任何日志实现/binding 进入插件 JAR */
    private static void checkLoggingForbidden(String entryName, ValidationResult result) {
        for (String prefix : FORBIDDEN_LOG_PREFIXES) {
            if (entryName.startsWith(prefix)) {
                result.add("铁律4-日志统一走网关：插件 JAR 不得包含日志类 " + entryName);
                return;
            }
        }
        if (FORBIDDEN_LOG_RESOURCES.contains(entryName)) {
            result.add("铁律4-日志统一走网关：插件 JAR 不得包含日志 binding 服务文件 " + entryName);
        }
    }

    /** 铁律 1 & 3：契约类由网关提供，插件 JAR 内不得出现（含改包名副本） */
    private static void checkContractEntry(String entry, ValidationResult result) {
        if (entry.startsWith("plugin/") || entry.equals("model/CertificateContext.class")) {
            result.add("铁律1-禁止打包 plugin-api：插件 JAR 不得包含契约类 " + entry);
            return;
        }
        String simpleName = entry.substring(entry.lastIndexOf('/') + 1, entry.length() - 6);
        if (CONTRACT_SIMPLE_NAMES.contains(simpleName)) {
            result.add("铁律3-契约类包名固定：疑似改包名的契约类 " + entry);
        }
    }

    /** 铁律 2：解析 class 常量池中引用的类，逐一确认可解析 */
    private static void checkDependencies(JarFile jar, String entry, Set<String> classEntryNames,
                                          ClassLoader parent, ValidationResult result) {
        try (InputStream in = jar.getInputStream(jar.getJarEntry(entry))) {
            Set<String> referenced = readReferencedClasses(in);
            for (String raw : referenced) {
                String binaryName = toBinaryName(raw);
                if (binaryName == null || isJdkClass(binaryName)) continue;
                if (binaryName.startsWith(CONTRACT_PACKAGE) || binaryName.equals(CONTRACT_MODEL_CLASS)) continue;
                if (classEntryNames.contains(binaryName)) continue;
                if (parent != null && canLoad(parent, binaryName)) continue;
                result.add("铁律2-依赖必须打进 fat-jar：" + entry + " 引用了找不到的类 " + binaryName);
            }
        } catch (IOException e) {
            result.add("无法解析 class 常量池: " + entry + " (" + e.getMessage() + ")");
        }
    }

    /** 读取 class 常量池中的 CONSTANT_Class 引用（内部名，如 java/lang/String） */
    private static Set<String> readReferencedClasses(InputStream in) throws IOException {
        DataInputStream dis = new DataInputStream(in);
        if (dis.readInt() != 0xCAFEBABE) {
            throw new IOException("不是合法的 class 文件");
        }
        dis.readUnsignedShort(); // minor version
        dis.readUnsignedShort(); // major version
        int cpCount = dis.readUnsignedShort();
        String[] utf8 = new String[cpCount];
        int[] classNameIndex = new int[cpCount];

        for (int i = 1; i < cpCount; i++) {
            int tag = dis.readUnsignedByte();
            switch (tag) {
                case 1: // CONSTANT_Utf8
                    utf8[i] = dis.readUTF();
                    break;
                case 7: // CONSTANT_Class
                    classNameIndex[i] = dis.readUnsignedShort();
                    break;
                case 8:  // String
                case 16: // MethodType
                case 19: // Module
                case 20: // Package
                    dis.readUnsignedShort();
                    break;
                case 3:  // Integer
                case 4:  // Float
                case 9:  // Fieldref
                case 10: // Methodref
                case 11: // InterfaceMethodref
                case 12: // NameAndType
                case 17: // Dynamic
                case 18: // InvokeDynamic
                    dis.readInt();
                    break;
                case 5:  // Long
                case 6:  // Double
                    dis.readLong();
                    i++; // 占两个常量池槽位
                    break;
                case 15: // MethodHandle
                    dis.readUnsignedByte();
                    dis.readUnsignedShort();
                    break;
                default:
                    throw new IOException("未知常量池 tag=" + tag);
            }
        }

        Set<String> refs = new LinkedHashSet<>();
        for (int i = 1; i < cpCount; i++) {
            if (classNameIndex[i] != 0) {
                String name = utf8[classNameIndex[i]];
                if (name != null && !name.isEmpty()) refs.add(name);
            }
        }
        return refs;
    }

    /** 把 JVM 内部名/描述符转换为二进制类名；基本类型与数组元素为原始类型时返回 null */
    private static String toBinaryName(String raw) {
        String name = raw;
        while (name.startsWith("[")) name = name.substring(1);
        if (name.isEmpty()) return null;
        if (name.length() == 1 && "BCDFIJSZV".indexOf(name.charAt(0)) >= 0) return null;
        if (name.startsWith("L") && name.endsWith(";")) name = name.substring(1, name.length() - 1);
        return name.replace('/', '.');
    }

    private static boolean isJdkClass(String binaryName) {
        for (String prefix : JDK_PREFIXES) {
            if (binaryName.startsWith(prefix)) return true;
        }
        return false;
    }

    /** 用父加载器尝试解析类（不触发静态初始化） */
    private static boolean canLoad(ClassLoader parent, String binaryName) {
        try {
            Class.forName(binaryName, false, parent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
