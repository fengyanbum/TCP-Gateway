package repository;

import Util.JdbcUtil;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 基于SQLite的通用配置存储实现
 * <p>
 * 自动创建数据库文件和表结构，适合嵌入式场景使用。
 */
public class SqliteConfigRepository extends JdbcConfigRepository {

    public SqliteConfigRepository(String dbPath) {
        super(createConnection(dbPath));
        initTables(getConnection());
    }

    private static Connection createConnection(String dbPath) {
        File dbFile = new File(dbPath);
        File parentDir = dbFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        try {
            return JdbcUtil.getConnection("org.sqlite.JDBC", "jdbc:sqlite:" + dbPath, "", "");
        } catch (ClassNotFoundException | SQLException e) {
            throw new RuntimeException("SQLite连接初始化失败: " + dbPath, e);
        }
    }

    /**
     * 从classpath加载SQL脚本并执行建表
     */
    private void initTables(Connection conn) {
        try (Statement stmt = conn.createStatement();
             InputStream is = getClass().getResourceAsStream("/sql/init_sqlite.sql")) {

            if (is == null) {
                throw new RuntimeException("找不到SQL初始化脚本: /sql/init_sqlite.sql");
            }

            StringBuilder sqlBuffer = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                        continue;
                    }
                    sqlBuffer.append(line).append("\n");
                    if (trimmed.endsWith(";")) {
                        String sql = sqlBuffer.toString().trim();
                        if (!sql.isEmpty()) {
                            stmt.execute(sql);
                            sqlBuffer.setLength(0);
                        }
                    }
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("初始化SQLite表结构失败", e);
        } catch (Exception e) {
            throw new RuntimeException("读取SQL脚本失败", e);
        }
    }
}
