package repository;

import model.PortConfig;

import java.sql.SQLException;
import java.util.List;

/**
 * 端口配置表DAO
 */
public interface PortConfigDao {

    List<PortConfig> findAllEnabled() throws SQLException;

    PortConfig findByPort(int port) throws SQLException;

    void saveOrUpdate(PortConfig config) throws SQLException;

    void delete(int port) throws SQLException;
}
