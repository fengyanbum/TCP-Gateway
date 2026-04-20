package repository;

// repository/ConfigRepository.java
import model.PortConfig;

import java.util.List;

public interface ConfigRepository {

    // 查询全部启用的端口
    List<PortConfig> findAllEnabled();

    // 根据端口查询
    PortConfig findByPort(int port);

    // 保存/更新
    void saveOrUpdate(PortConfig config);

    // 删除
    void delete(int port);
}
