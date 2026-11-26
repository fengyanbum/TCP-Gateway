package repository;

import model.ServerOperationLog;

import java.sql.SQLException;
import java.util.List;

/**
 * Server操作日志表DAO
 */
public interface ServerOperationLogDao {

    List<ServerOperationLog> findAll() throws SQLException;

    List<ServerOperationLog> findByPort(int port) throws SQLException;

    List<ServerOperationLog> findByOperationType(String operationType) throws SQLException;

    List<ServerOperationLog> findByOperator(String operator) throws SQLException;

    List<ServerOperationLog> findByResultStatus(String resultStatus) throws SQLException;

    List<ServerOperationLog> findByTimeRange(long startTime, long endTime) throws SQLException;

    List<ServerOperationLog> findByPortAndTimeRange(int port, long startTime, long endTime) throws SQLException;

    void insert(ServerOperationLog log) throws SQLException;

    void delete(long id) throws SQLException;

    void deleteByTimeRange(long beforeTime) throws SQLException;

    int countByOperationType(String operationType) throws SQLException;
}
