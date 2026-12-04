package repository;

import model.PortConfig;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.util.List;

/**
 * PortConfig DAO：JdbcTemplate + 显式 RowMapper，无反射映射。
 */
public class PortConfigDaoImpl implements PortConfigDao {

    private static final RowMapper<PortConfig> ROW_MAPPER = (rs, rowNum) -> {
        PortConfig c = new PortConfig();
        c.id = JdbcValues.readLong(rs, "id");
        c.port = JdbcValues.readInt(rs, "port");
        c.jarPath = rs.getString("jar_path");
        c.className = rs.getString("class_name");
        c.status = JdbcValues.readInt(rs, "status");
        c.createTime = JdbcValues.readLong(rs, "create_time");
        c.updateTime = JdbcValues.readLong(rs, "update_time");
        return c;
    };

    private final JdbcTemplate jdbc;

    public PortConfigDaoImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PortConfig> findAllEnabled() {
        return jdbc.query("SELECT * FROM gw_port_config WHERE status = 1", ROW_MAPPER);
    }

    @Override
    public PortConfig findByPort(int port) {
        List<PortConfig> list = jdbc.query("SELECT * FROM gw_port_config WHERE port = ?", ROW_MAPPER, port);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public void saveOrUpdate(PortConfig config) {
        if (config.id > 0) {
            update(config);
        } else {
            insert(config);
        }
    }

    @Override
    public void delete(int port) {
        jdbc.update("DELETE FROM gw_port_config WHERE port = ?", port);
    }

    private void insert(PortConfig config) {
        long now = System.currentTimeMillis();
        String sql = "INSERT INTO gw_port_config(port, jar_path, class_name, status, create_time, update_time) "
                + "VALUES(?,?,?,?,?,?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setInt(1, config.port);
            ps.setString(2, config.jarPath);
            ps.setString(3, config.className);
            ps.setInt(4, config.status);
            ps.setLong(5, now);
            ps.setLong(6, now);
            return ps;
        }, keyHolder);
        if (keyHolder.getKey() != null) {
            config.id = keyHolder.getKey().longValue();
        }
    }

    private void update(PortConfig config) {
        jdbc.update("UPDATE gw_port_config SET port=?, jar_path=?, class_name=?, "
                        + "status=?, update_time=? WHERE id=?",
                config.port, config.jarPath, config.className, config.status,
                System.currentTimeMillis(), config.id);
    }
}
