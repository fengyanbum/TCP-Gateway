package repository;

import model.ServerStatusInfo;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Server状态信息表DAO
 */
public interface ServerStatusInfoDao {

    List<ServerStatusInfo> findAll() throws SQLException;

    List<ServerStatusInfo> findByStatus(int status) throws SQLException;

    Optional<ServerStatusInfo> findById(long id) throws SQLException;

    Optional<ServerStatusInfo> findByPort(int port) throws SQLException;

    List<ServerStatusInfo> findRunningServers() throws SQLException;

    void insert(ServerStatusInfo statusInfo) throws SQLException;

    void update(ServerStatusInfo statusInfo) throws SQLException;

    void updateRunningStatus(int port, boolean running) throws SQLException;

    void incrementRestartCount(int port) throws SQLException;

    void delete(long id) throws SQLException;

    int countRunning() throws SQLException;
}
