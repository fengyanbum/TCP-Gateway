package app;

import core.ServerManager;
import model.PortConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import plugin.CryptoService;
import repository.ConfigRepository;

/**
 * 网关生命周期：Spring 容器就绪后自动恢复已启用端口；容器关闭时停止全部端口。
 */
@Component
public class GatewayLifecycle implements ApplicationRunner, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GatewayLifecycle.class);

    private final ConfigRepository repo;
    private final ServerManager manager;

    /** 注入以确保 CryptoService 在端口恢复（插件 init）前完成注册 */
    @SuppressWarnings("unused")
    private final CryptoService cryptoService;

    public GatewayLifecycle(ConfigRepository repo, ServerManager manager, CryptoService cryptoService) {
        this.repo = repo;
        this.manager = manager;
        this.cryptoService = cryptoService;
    }

    @Override
    public void run(ApplicationArguments args) {
        java.util.List<PortConfig> configs;
        try {
            configs = repo.getPortConfigDao().findAllEnabled();
        } catch (Exception e) {
            log.error("加载端口配置失败，跳过自动恢复", e);
            return;
        }
        for (PortConfig config : configs) {
            try {
                manager.start(config);
                log.info("端口恢复成功: {}", config.port);
            } catch (Exception e) {
                log.error("端口恢复失败: {}", config.port, e);
            }
        }
    }

    @Override
    public void close() {
        manager.stopAll();
        log.info("网关端口已全部停止");
    }
}
