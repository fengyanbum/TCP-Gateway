package repository;

import core.ForwardRuleRepository;
import core.ForwardRuleRepositoryImpl;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 基于 Spring JdbcTemplate 的通用配置存储基类。
 * <p>
 * 聚合所有 DAO 实现；无 JdbcUtil、无反射映射，SQL 与 RowMapper 显式声明。
 */
public class JdbcConfigRepository implements ConfigRepository {

    private final PortConfigDao portConfigDao;
    private final CertificateInfoDao certificateInfoDao;
    private final ServerOperationLogDao serverOperationLogDao;
    private final ServerStatusInfoDao serverStatusInfoDao;
    private final ForwardRuleRepository forwardRuleRepository;

    public JdbcConfigRepository(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.portConfigDao = new PortConfigDaoImpl(jdbc);
        this.certificateInfoDao = new CertificateInfoDaoImpl(jdbc);
        this.serverOperationLogDao = new ServerOperationLogDaoImpl(jdbc);
        this.serverStatusInfoDao = new ServerStatusInfoDaoImpl(jdbc);
        this.forwardRuleRepository = new ForwardRuleRepositoryImpl(jdbc, txManager);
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
    public ForwardRuleRepository getForwardRuleRepository() {
        return forwardRuleRepository;
    }
}
