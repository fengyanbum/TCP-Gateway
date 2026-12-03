package repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 基于 SQLite 的配置存储实现。
 * <p>
 * 建表脚本 {@code /sql/init_sqlite.sql} 不再随启动自动执行，部署时需按初始化说明手动建表。
 * </p>
 */
public class SqliteConfigRepository extends JdbcConfigRepository {

    public SqliteConfigRepository(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        super(jdbc, txManager);
    }
}
