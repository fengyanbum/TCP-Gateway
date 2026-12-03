package repository;

import model.ServerStatusInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

/**
 * ServerStatusInfo DAO：JdbcTemplate + 显式 RowMapper，无反射映射。
 */
public class ServerStatusInfoDaoImpl implements ServerStatusInfoDao {

    private static final RowMapper<ServerStatusInfo> ROW_MAPPER = (rs, rowNum) -> {
        ServerStatusInfo s = new ServerStatusInfo();
        s.id = JdbcValues.readLong(rs, "id");
        s.port = JdbcValues.readInt(rs, "port");
        s.running = JdbcValues.readBoolean(rs, "running");
        s.startTime = JdbcValues.readLong(rs, "start_time");
        s.stopTime = JdbcValues.readLong(rs, "stop_time");
        s.restartCount = JdbcValues.readInt(rs, "restart_count");
        s.configId = JdbcValues.readNullableLong(rs, "config_id");
        s.pluginName = rs.getString("plugin_name");
        s.channelId = rs.getString("channel_id");
        s.classLoaderInfo = rs.getString("class_loader_info");
        s.status = JdbcValues.readInt(rs, "status");
        s.createTime = JdbcValues.readLong(rs, "create_time");
        s.updateTime = JdbcValues.readLong(rs, "update_time");
        return s;
    };

    private final JdbcTemplate jdbc;

    public ServerStatusInfoDaoImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServerStatusInfo> findAll() {
        return jdbc.query("SELECT * FROM gw_server_status_info ORDER BY id", ROW_MAPPER);
    }

    @Override
    public List<ServerStatusInfo> findByStatus(int status) {
        return jdbc.query("SELECT * FROM gw_server_status_info WHERE status = ? ORDER BY id", ROW_MAPPER, status);
    }

    @Override
    public Optional<ServerStatusInfo> findById(long id) {
        List<ServerStatusInfo> list = jdbc.query("SELECT * FROM gw_server_status_info WHERE id = ?", ROW_MAPPER, id);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public Optional<ServerStatusInfo> findByPort(int port) {
        List<ServerStatusInfo> list = jdbc.query("SELECT * FROM gw_server_status_info WHERE port = ?", ROW_MAPPER, port);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public List<ServerStatusInfo> findRunningServers() {
        return jdbc.query("SELECT * FROM gw_server_status_info WHERE running = 1 ORDER BY port", ROW_MAPPER);
    }

    @Override
    public void insert(ServerStatusInfo statusInfo) {
        long now = System.currentTimeMillis();
        String sql = "INSERT INTO gw_server_status_info(port, running, start_time, stop_time, restart_count, "
                + "config_id, plugin_name, channel_id, class_loader_info, status, create_time, update_time) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setInt(1, statusInfo.port);
            ps.setInt(2, statusInfo.running ? 1 : 0);
            ps.setLong(3, statusInfo.startTime);
            ps.setLong(4, statusInfo.stopTime);
            ps.setInt(5, statusInfo.restartCount);
            if (statusInfo.configId == null) ps.setNull(6, java.sql.Types.INTEGER);
            else ps.setLong(6, statusInfo.configId);
            ps.setString(7, statusInfo.pluginName);
            ps.setString(8, statusInfo.channelId);
            ps.setString(9, statusInfo.classLoaderInfo);
            ps.setInt(10, statusInfo.status);
            ps.setLong(11, now);
            ps.setLong(12, now);
            return ps;
        }, keyHolder);
        if (keyHolder.getKey() != null) {
            statusInfo.id = keyHolder.getKey().longValue();
        }
    }

    @Override
    public void update(ServerStatusInfo statusInfo) {
        jdbc.update("UPDATE gw_server_status_info SET port=?, running=?, start_time=?, stop_time=?, "
                        + "restart_count=?, config_id=?, plugin_name=?, channel_id=?, class_loader_info=?, "
                        + "status=?, update_time=? WHERE id=?",
                statusInfo.port, statusInfo.running ? 1 : 0, statusInfo.startTime, statusInfo.stopTime,
                statusInfo.restartCount, statusInfo.configId, statusInfo.pluginName, statusInfo.channelId,
                statusInfo.classLoaderInfo, statusInfo.status, System.currentTimeMillis(), statusInfo.id);
    }

    @Override
    public void updateRunningStatus(int port, boolean running) {
        jdbc.update("UPDATE gw_server_status_info SET running=?, update_time=? WHERE port=?",
                running ? 1 : 0, System.currentTimeMillis(), port);
    }

    @Override
    public void incrementRestartCount(int port) {
        jdbc.update("UPDATE gw_server_status_info SET restart_count=restart_count+1, "
                + "update_time=? WHERE port=?", System.currentTimeMillis(), port);
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM gw_server_status_info WHERE id = ?", id);
    }

    @Override
    public int countRunning() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM gw_server_status_info WHERE running = 1",
                Integer.class);
        return count == null ? 0 : count;
    }
}
