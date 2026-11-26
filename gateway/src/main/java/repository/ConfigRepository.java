package repository;

import core.ServerGroupRepository;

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

    /** 服务器组仓储（v2 转发） */
    ServerGroupRepository getServerGroupRepository();
}
