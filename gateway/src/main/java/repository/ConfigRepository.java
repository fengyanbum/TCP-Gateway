package repository;

import core.ForwardRuleRepository;

/**
 * 通用配置存储接口
 * <p>
 * 聚合所有配置相关的数据访问能力，包括端口配置、证书信息、操作日志、服务器状态等。
 */
public interface ConfigRepository {

    PortConfigDao getPortConfigDao();

    CertificateInfoDao getCertificateInfoDao();

    ServerOperationLogDao getServerOperationLogDao();

    ServerStatusInfoDao getServerStatusInfoDao();

    /** 转发规则仓储（url 路由） */
    ForwardRuleRepository getForwardRuleRepository();
}
