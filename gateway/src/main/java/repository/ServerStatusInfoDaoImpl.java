package repository;

import Util.JdbcUtil;
import model.ServerStatusInfo;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * ServerStatusInfo DAO JdbcUtil实现
 */
public class ServerStatusInfoDaoImpl implements ServerStatusInfoDao {

    private final Connection conn;

    public ServerStatusInfoDaoImpl(Connection conn) {
        this.conn = conn;
    }

    @Override
    public List<ServerStatusInfo> findAll() throws SQLException {
        String sql = "SELECT * FROM server_status_info ORDER BY id";
        return JdbcUtil.ListQueryByDataBean(conn, ServerStatusInfo.class, sql);
    }

    @Override
    public List<ServerStatusInfo> findByStatus(int status) throws SQLException {
        String sql = "SELECT * FROM server_status_info WHERE status = ? ORDER BY id";
        return JdbcUtil.ListQueryByDataBean(conn, ServerStatusInfo.class, sql, new Object[]{status});
    }

    @Override
    public Optional<ServerStatusInfo> findById(long id) throws SQLException {
        String sql = "SELECT * FROM server_status_info WHERE id = ?";
        List<ServerStatusInfo> list = JdbcUtil.ListQueryByDataBean(conn, ServerStatusInfo.class, sql, new Object[]{id});
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public Optional<ServerStatusInfo> findByPort(int port) throws SQLException {
        String sql = "SELECT * FROM server_status_info WHERE port = ?";
        List<ServerStatusInfo> list = JdbcUtil.ListQueryByDataBean(conn, ServerStatusInfo.class, sql, new Object[]{port});
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public List<ServerStatusInfo> findRunningServers() throws SQLException {
        String sql = "SELECT * FROM server_status_info WHERE running = 1 ORDER BY port";
        return JdbcUtil.ListQueryByDataBean(conn, ServerStatusInfo.class, sql);
    }

    @Override
    public void insert(ServerStatusInfo statusInfo) throws SQLException {
        JdbcUtil.executeInsert(conn, "server_status_info", statusInfo);
    }

    @Override
    public void update(ServerStatusInfo statusInfo) throws SQLException {
        HashMap<String, Object> colMap = buildUpdateMap(statusInfo);
        JdbcUtil.executeUpdate(conn, "server_status_info", colMap, "WHERE id=?", new Object[]{statusInfo.id});
    }

    @Override
    public void updateRunningStatus(int port, boolean running) throws SQLException {
        String sql = "UPDATE server_status_info SET running=?, update_time=CURRENT_TIMESTAMP WHERE port=?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{running ? 1 : 0, port});
    }

    @Override
    public void incrementRestartCount(int port) throws SQLException {
        String sql = "UPDATE server_status_info SET restart_count=restart_count+1, update_time=CURRENT_TIMESTAMP WHERE port=?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{port});
    }

    @Override
    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM server_status_info WHERE id = ?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{id});
    }

    @Override
    public int countRunning() throws SQLException {
        String sql = "SELECT COUNT(*) FROM server_status_info WHERE running = 1";
        return JdbcUtil.getIntResult(conn, sql);
    }

    private HashMap<String, Object> buildUpdateMap(ServerStatusInfo info) {
        HashMap<String, Object> colMap = new HashMap<>();
        colMap.put("port", info.port);
        colMap.put("running", info.running ? 1 : 0);
        colMap.put("startTime", info.startTime);
        colMap.put("stopTime", info.stopTime);
        colMap.put("restartCount", info.restartCount);
        colMap.put("configId", info.configId);
        colMap.put("pluginName", info.pluginName);
        colMap.put("channelId", info.channelId);
        colMap.put("classLoaderInfo", info.classLoaderInfo);
        colMap.put("status", info.status);
        return colMap;
    }
}
