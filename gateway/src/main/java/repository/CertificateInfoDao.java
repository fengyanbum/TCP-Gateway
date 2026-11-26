package repository;

import model.CertificateInfo;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * 证书信息表DAO
 */
public interface CertificateInfoDao {

    List<CertificateInfo> findAll() throws SQLException;

    List<CertificateInfo> findByStatus(int status) throws SQLException;

    Optional<CertificateInfo> findById(long id) throws SQLException;

    Optional<CertificateInfo> findByCertName(String certName) throws SQLException;

    List<CertificateInfo> findByCertType(String certType) throws SQLException;

    void insert(CertificateInfo certInfo) throws SQLException;

    void update(CertificateInfo certInfo) throws SQLException;

    void delete(long id) throws SQLException;

    int countByCertType(String certType) throws SQLException;
}
