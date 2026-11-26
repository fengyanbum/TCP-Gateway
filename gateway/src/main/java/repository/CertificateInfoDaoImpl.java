package repository;

import Util.JdbcUtil;
import model.CertificateInfo;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * CertificateInfo DAO JdbcUtilʵ��
 */
public class CertificateInfoDaoImpl implements CertificateInfoDao {

    private final Connection conn;

    public CertificateInfoDaoImpl(Connection conn) {
        this.conn = conn;
    }

    @Override
    public List<CertificateInfo> findAll() throws SQLException {
        String sql = "SELECT * FROM certificate_info ORDER BY id";
        return JdbcUtil.ListQueryByDataBean(conn, CertificateInfo.class, sql);
    }

    @Override
    public List<CertificateInfo> findByStatus(int status) throws SQLException {
        String sql = "SELECT * FROM certificate_info WHERE status = ? ORDER BY id";
        return JdbcUtil.ListQueryByDataBean(conn, CertificateInfo.class, sql, new Object[]{status});
    }

    @Override
    public Optional<CertificateInfo> findById(long id) throws SQLException {
        String sql = "SELECT * FROM certificate_info WHERE id = ?";
        List<CertificateInfo> list = JdbcUtil.ListQueryByDataBean(conn, CertificateInfo.class, sql, new Object[]{id});
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public Optional<CertificateInfo> findByCertName(String certName) throws SQLException {
        String sql = "SELECT * FROM certificate_info WHERE cert_name = ?";
        List<CertificateInfo> list = JdbcUtil.ListQueryByDataBean(conn, CertificateInfo.class, sql, new Object[]{certName});
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public List<CertificateInfo> findByCertType(String certType) throws SQLException {
        String sql = "SELECT * FROM certificate_info WHERE cert_type = ? ORDER BY id";
        return JdbcUtil.ListQueryByDataBean(conn, CertificateInfo.class, sql, new Object[]{certType});
    }

    @Override
    public void insert(CertificateInfo certInfo) throws SQLException {
        JdbcUtil.executeInsert(conn, "certificate_info", certInfo);
    }

    @Override
    public void update(CertificateInfo certInfo) throws SQLException {
        HashMap<String, Object> colMap = new HashMap<>();
        colMap.put("certName", certInfo.certName);
        colMap.put("certType", certInfo.certType);
        colMap.put("vendor", certInfo.vendor);
        colMap.put("serverURL", certInfo.serverURL);
        colMap.put("username", certInfo.username);
        colMap.put("password", certInfo.password);
        colMap.put("certDN", certInfo.certDN);
        colMap.put("certSN", certInfo.certSN);
        colMap.put("extData", certInfo.extData);
        colMap.put("status", certInfo.status);
        JdbcUtil.executeUpdate(conn, "certificate_info", colMap, "WHERE id=?", new Object[]{certInfo.id});
    }

    @Override
    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM certificate_info WHERE id = ?";
        JdbcUtil.executeUpdate(conn, sql, new Object[]{id});
    }

    @Override
    public int countByCertType(String certType) throws SQLException {
        String sql = "SELECT COUNT(*) FROM certificate_info WHERE cert_type = ?";
        return JdbcUtil.getIntResult(conn, sql, new Object[]{certType});
    }
}
