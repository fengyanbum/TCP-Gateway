package repository;

import Util.JdbcUtil;
import model.ServerOperationLog;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * ServerOperationLog DAO JdbcUtil实现
 */
public class ServerOperationLogDaoImpl implements ServerOperationLogDao {

    private final Connection conn;

    public ServerOperationLogDaoImpl(Connection conn) {
        this.conn = conn;
    }

    @Override
    public List<ServerOperationLog> findAll() throws SQLException {
        String sql = "SELECT * FROM server_operation_log ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql);
    }

    @Override
    public List<ServerOperationLog> findByPort(int port) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE port = ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{port});
    }

    @Override
    public List<ServerOperationLog> findByOperationType(String operationType) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE operation_type = ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{operationType});
    }

    @Override
    public List<ServerOperationLog> findByOperator(String operator) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE operator = ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{operator});
    }

    @Override
    public List<ServerOperationLog> findByResultStatus(String resultStatus) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE result_status = ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{resultStatus});
    }

    @Override
    public List<ServerOperationLog> findByTimeRange(long startTime, long endTime) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE create_time BETWEEN ? AND ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{startTime, endTime});
    }

    @Override
    public List<ServerOperationLog> findByPortAndTimeRange(int port, long startTime, long endTime) throws SQLException {
        String sql = "SELECT * FROM server_operation_log WHERE port = ? AND create_time BETWEEN ? AND ? ORDER BY create_time DESC";
        return JdbcUtil.ListQueryByDataBean(conn, ServerOperationLog.class, sql, new Object[]{port, startTime, endTime});
    }

    @Override
    public void insert(ServerOperationLog log) throws SQLException {
        JdbcUtil.executeInsert(conn, "server_operation_log", log);
    }

    @Override
    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM server_operation_log WHERE id = ?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{id});
    }

    @Override
    public void deleteByTimeRange(long beforeTime) throws SQLException {
        String sql = "DELETE FROM server_operation_log WHERE create_time < ?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{beforeTime});
    }

    @Override
    public int countByOperationType(String operationType) throws SQLException {
        String sql = "SELECT COUNT(*) FROM server_operation_log WHERE operation_type = ?";
        return JdbcUtil.getIntResult(conn, sql, new Object[]{operationType});
    }
}
