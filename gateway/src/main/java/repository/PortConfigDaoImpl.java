package repository;

import Util.JdbcUtil;
import model.PortConfig;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;

/**
 * PortConfig 数据库实现
 */
public class PortConfigDaoImpl implements PortConfigDao {

    private final Connection conn;

    public PortConfigDaoImpl(Connection conn) {
        this.conn = conn;
    }

    @Override
    public List<PortConfig> findAllEnabled() throws SQLException {
        String sql = "SELECT * FROM port_config WHERE status = 1";
        return JdbcUtil.ListQueryByDataBean(conn, PortConfig.class, sql);
    }

    @Override
    public PortConfig findByPort(int port) throws SQLException {
        String sql = "SELECT * FROM port_config WHERE port = ?";
        List<PortConfig> list = JdbcUtil.ListQueryByDataBean(conn, PortConfig.class, sql, new Object[]{port});
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public void saveOrUpdate(PortConfig config) throws SQLException {
        if (config.id > 0) {
            update(config);
        } else {
            insert(config);
        }
    }

    @Override
    public void delete(int port) throws SQLException {
        String sql = "DELETE FROM port_config WHERE port = ?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{port});
    }

    private void insert(PortConfig config) throws SQLException {
        HashMap<String, Object> colMap = new HashMap<>();
        colMap.put("jar_path", config.jarPath);
        colMap.put("class_name", config.className);
        colMap.put("length_header_length", config.lengthHeaderLength);
        colMap.put("need_decrypt", config.needDecrypt ? 1 : 0);
        colMap.put("need_encrypt", config.needEncrypt ? 1 : 0);
        colMap.put("need_verify", config.needVerify ? 1 : 0);
        colMap.put("need_sign", config.needSign ? 1 : 0);
        // 证书引用（取代原 10 个内联设备字段）
        colMap.put("sign_cert_id", config.signCertId);
        colMap.put("encrypt_cert_id", config.encryptCertId);
        colMap.put("status", config.status);
        // v2 转发字段（snake_case 列名，见 DATABASE 已知坑）
        colMap.put("server_group_name", config.serverGroupName);
        colMap.put("forward_strategy", config.forwardStrategy);
        colMap.put("forward_timeout_ms", config.forwardTimeoutMs);
        JdbcUtil.executeInsert(conn, "port_config", colMap);
    }

    private void update(PortConfig config) throws SQLException {
        HashMap<String, Object> colMap = new HashMap<>();
        colMap.put("jar_path", config.jarPath);
        colMap.put("class_name", config.className);
        colMap.put("length_header_length", config.lengthHeaderLength);
        colMap.put("need_decrypt", config.needDecrypt ? 1 : 0);
        colMap.put("need_encrypt", config.needEncrypt ? 1 : 0);
        colMap.put("need_verify", config.needVerify ? 1 : 0);
        colMap.put("need_sign", config.needSign ? 1 : 0);
        // 证书引用（取代原 10 个内联设备字段）
        colMap.put("sign_cert_id", config.signCertId);
        colMap.put("encrypt_cert_id", config.encryptCertId);
        colMap.put("status", config.status);
        // v2 转发字段（snake_case 列名）
        colMap.put("server_group_name", config.serverGroupName);
        colMap.put("forward_strategy", config.forwardStrategy);
        colMap.put("forward_timeout_ms", config.forwardTimeoutMs);
        JdbcUtil.executeUpdate(conn, "port_config", colMap, "WHERE id=?", new Object[]{config.id});
    }
}
