package repository;

import core.ForwardRuleRepository;

/**
 * 通用配置存储接口
 * <p>
 * 聚合端口配置、证书信息与转发规则的数据访问能力。
 */
public interface ConfigRepository {

    PortConfigDao getPortConfigDao();

    CertificateInfoDao getCertificateInfoDao();

    /** 转发规则仓储（url 路由） */
    ForwardRuleRepository getForwardRuleRepository();
}
