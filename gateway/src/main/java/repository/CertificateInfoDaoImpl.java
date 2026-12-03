package repository;

import model.CertificateInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

/**
 * CertificateInfo DAO：JdbcTemplate + 显式 RowMapper，无反射映射。
 */
public class CertificateInfoDaoImpl implements CertificateInfoDao {

    private static final RowMapper<CertificateInfo> ROW_MAPPER = (rs, rowNum) -> {
        CertificateInfo c = new CertificateInfo();
        c.id = JdbcValues.readLong(rs, "id");
        c.certName = rs.getString("cert_name");
        c.certType = rs.getString("cert_type");
        c.vendor = rs.getString("vendor");
        c.serverURL = rs.getString("server_url");
        c.username = rs.getString("username");
        c.password = rs.getString("password");
        c.certDN = rs.getString("cert_dn");
        c.certSN = rs.getString("cert_sn");
        c.extData = rs.getString("ext_data");
        String expireTime = rs.getString("expire_time");
        c.expireTime = expireTime == null ? "" : expireTime;
        c.status = JdbcValues.readInt(rs, "status");
        c.createTime = JdbcValues.readLong(rs, "create_time");
        c.updateTime = JdbcValues.readLong(rs, "update_time");
        return c;
    };

    private final JdbcTemplate jdbc;

    public CertificateInfoDaoImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CertificateInfo> findAll() {
        return jdbc.query("SELECT * FROM gw_certificate_info ORDER BY id", ROW_MAPPER);
    }

    @Override
    public List<CertificateInfo> findByStatus(int status) {
        return jdbc.query("SELECT * FROM gw_certificate_info WHERE status = ? ORDER BY id", ROW_MAPPER, status);
    }

    @Override
    public Optional<CertificateInfo> findById(long id) {
        List<CertificateInfo> list = jdbc.query("SELECT * FROM gw_certificate_info WHERE id = ?", ROW_MAPPER, id);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public Optional<CertificateInfo> findByCertName(String certName) {
        List<CertificateInfo> list = jdbc.query("SELECT * FROM gw_certificate_info WHERE cert_name = ?", ROW_MAPPER, certName);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public List<CertificateInfo> findByCertType(String certType) {
        return jdbc.query("SELECT * FROM gw_certificate_info WHERE cert_type = ? ORDER BY id", ROW_MAPPER, certType);
    }

    @Override
    public void insert(CertificateInfo certInfo) {
        long now = System.currentTimeMillis();
        String sql = "INSERT INTO gw_certificate_info(cert_name, cert_type, vendor, server_url, username, "
                + "password, cert_dn, cert_sn, ext_data, expire_time, status, create_time, update_time) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            ps.setString(1, certInfo.certName);
            ps.setString(2, certInfo.certType);
            ps.setString(3, certInfo.vendor);
            ps.setString(4, certInfo.serverURL);
            ps.setString(5, certInfo.username);
            ps.setString(6, certInfo.password);
            ps.setString(7, certInfo.certDN);
            ps.setString(8, certInfo.certSN);
            ps.setString(9, certInfo.extData);
            ps.setString(10, certInfo.expireTime == null ? "" : certInfo.expireTime);
            ps.setInt(11, certInfo.status);
            ps.setLong(12, now);
            ps.setLong(13, now);
            return ps;
        }, keyHolder);
        if (keyHolder.getKey() != null) {
            certInfo.id = keyHolder.getKey().longValue();
        }
    }

    @Override
    public void update(CertificateInfo certInfo) {
        jdbc.update("UPDATE gw_certificate_info SET cert_name=?, cert_type=?, vendor=?, server_url=?, "
                        + "username=?, password=?, cert_dn=?, cert_sn=?, ext_data=?, expire_time=?, status=?, "
                        + "update_time=? WHERE id=?",
                certInfo.certName, certInfo.certType, certInfo.vendor, certInfo.serverURL,
                certInfo.username, certInfo.password, certInfo.certDN, certInfo.certSN,
                certInfo.extData, certInfo.expireTime == null ? "" : certInfo.expireTime,
                certInfo.status, System.currentTimeMillis(), certInfo.id);
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM gw_certificate_info WHERE id = ?", id);
    }

    @Override
    public int countByCertType(String certType) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM gw_certificate_info WHERE cert_type = ?",
                Integer.class, certType);
        return count == null ? 0 : count;
    }
}
