package repository;

import core.ServerGroupRepository;
import core.ServerGroupRepositoryImpl;

import java.sql.Connection;

/**
 * 基于JDBC的通用配置存储基类
 * <p>
 * 聚合所有DAO实现，子类可扩展特定数据库逻辑。
 */
public class JdbcConfigRepository implements ConfigRepository {

    protected final Connection conn;
    private final PortConfigDao portConfigDao;
    private final CertificateInfoDao certificateInfoDao;
    private final ServerOperationLogDao serverOperationLogDao;
    private final ServerStatusInfoDao serverStatusInfoDao;
    private final ServerGroupRepository serverGroupRepository;

    public JdbcConfigRepository(Connection conn) {
        this.conn = conn;
        this.portConfigDao = new PortConfigDaoImpl(conn);
        this.certificateInfoDao = new CertificateInfoDaoImpl(conn);
        this.serverOperationLogDao = new ServerOperationLogDaoImpl(conn);
        this.serverStatusInfoDao = new ServerStatusInfoDaoImpl(conn);
        this.serverGroupRepository = new ServerGroupRepositoryImpl(conn);
    }

    protected Connection getConnection() {
        return conn;
    }

    @Override
    public PortConfigDao getPortConfigDao() {
        return portConfigDao;
    }

    @Override
    public CertificateInfoDao getCertificateInfoDao() {
        return certificateInfoDao;
    }

    @Override
    public ServerOperationLogDao getServerOperationLogDao() {
        return serverOperationLogDao;
    }

    @Override
    public ServerStatusInfoDao getServerStatusInfoDao() {
        return serverStatusInfoDao;
    }

    @Override
    public ServerGroupRepository getServerGroupRepository() {
        return serverGroupRepository;
    }
}
