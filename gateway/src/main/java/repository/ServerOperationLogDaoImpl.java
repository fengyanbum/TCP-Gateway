package repository;

import model.ServerOperationLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.util.List;

/**
 * ServerOperationLog DAO：JdbcTemplate + 显式 RowMapper，无反射映射。
 */
public class ServerOperationLogDaoImpl implements ServerOperationLogDao {

    private static final RowMapper<ServerOperationLog> ROW_MAPPER = (rs, rowNum) -> {
        ServerOperationLog log = new ServerOperationLog();
        log.id = JdbcValues.readLong(rs, "id");
        log.port = JdbcValues.readInt(rs, "port");
        log.operationType = rs.getString("operation_type");
        log.operationDesc = rs.getString("operation_desc");
        log.operator = rs.getString("operator");
        log.ipAddress = rs.getString("ip_address");
        log.requestData = rs.getString("request_data");
        log.responseData = rs.getString("response_data");
        log.resultStatus = rs.getString("result_status");
        log.errorMessage = rs.getString("error_message");
        log.durationMs = JdbcValues.readNullableLong(rs, "duration_ms");
        log.createTime = JdbcValues.readLong(rs, "create_time");
        return log;
    };

    private final JdbcTemplate jdbc;

    public ServerOperationLogDaoImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServerOperationLog> findAll() {
        return jdbc.query("SELECT * FROM gw_server_operation_log ORDER BY create_time DESC", ROW_MAPPER);
    }

    @Override
    public List<ServerOperationLog> findByPort(int port) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE port = ? ORDER BY create_time DESC",
                ROW_MAPPER, port);
    }

    @Override
    public List<ServerOperationLog> findByOperationType(String operationType) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE operation_type = ? ORDER BY create_time DESC",
                ROW_MAPPER, operationType);
    }

    @Override
    public List<ServerOperationLog> findByOperator(String operator) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE operator = ? ORDER BY create_time DESC",
                ROW_MAPPER, operator);
    }

    @Override
    public List<ServerOperationLog> findByResultStatus(String resultStatus) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE result_status = ? ORDER BY create_time DESC",
                ROW_MAPPER, resultStatus);
    }

    @Override
    public List<ServerOperationLog> findByTimeRange(long startTime, long endTime) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE create_time BETWEEN ? AND ? ORDER BY create_time DESC",
                ROW_MAPPER, startTime, endTime);
    }

    @Override
    public List<ServerOperationLog> findByPortAndTimeRange(int port, long startTime, long endTime) {
        return jdbc.query("SELECT * FROM gw_server_operation_log WHERE port = ? AND create_time BETWEEN ? AND ? "
                + "ORDER BY create_time DESC", ROW_MAPPER, port, startTime, endTime);
    }

    @Override
    public void insert(ServerOperationLog log) {
        long createTime = log.createTime > 0 ? log.createTime : System.currentTimeMillis();
        String sql = "INSERT INTO gw_server_operation_log(port, operation_type, operation_desc, operator, "
                + "ip_address, request_data, response_data, result_status, error_message, duration_ms, create_time) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setInt(1, log.port);
            ps.setString(2, log.operationType);
            ps.setString(3, log.operationDesc);
            ps.setString(4, log.operator);
            ps.setString(5, log.ipAddress);
            ps.setString(6, log.requestData);
            ps.setString(7, log.responseData);
            ps.setString(8, log.resultStatus);
            ps.setString(9, log.errorMessage);
            if (log.durationMs == null) ps.setNull(10, java.sql.Types.INTEGER);
            else ps.setLong(10, log.durationMs);
            ps.setLong(11, createTime);
            return ps;
        }, keyHolder);
        if (keyHolder.getKey() != null) {
            log.id = keyHolder.getKey().longValue();
        }
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM gw_server_operation_log WHERE id = ?", id);
    }

    @Override
    public void deleteByTimeRange(long beforeTime) {
        jdbc.update("DELETE FROM gw_server_operation_log WHERE create_time < ?", beforeTime);
    }

    @Override
    public int countByOperationType(String operationType) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM gw_server_operation_log WHERE operation_type = ?",
                Integer.class, operationType);
        return count == null ? 0 : count;
    }
}
