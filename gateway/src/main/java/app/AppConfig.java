package app;

import api.AdminController;
import core.CryptoDeviceClientFactory;
import core.CryptoServiceImpl;
import core.PluginPathResolver;
import core.ServerManager;
import core.UnsupportedEncryptionClient;
import core.UnsupportedSigningClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import plugin.CryptoService;
import plugin.CryptoServiceRegistry;
import repository.ConfigRepository;
import repository.SqliteConfigRepository;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 网关核心 Bean 装配：数据库访问统一使用 Spring Boot 自动配置的
 * DataSource + JdbcTemplate + 事务管理器，不再使用 Util.JdbcUtil。
 */
@Configuration
@EnableConfigurationProperties(GatewayProperties.class)
public class AppConfig {

    @Bean
    public ConfigRepository configRepository(GatewayProperties properties,
                                             JdbcTemplate jdbc,
                                             PlatformTransactionManager txManager) {
        File dbFile = new File(properties.getDbPath());
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        return new SqliteConfigRepository(jdbc, txManager);
    }

    /** 转发扇出线程池（全局单例，供 PluginContextImpl 使用） */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService forwardExecutor() {
        return Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "forward-");
            t.setDaemon(true);
            return t;
        });
    }

    @Bean
    public PluginPathResolver pluginPathResolver(GatewayProperties properties) {
        return new PluginPathResolver(properties);
    }

    @Bean
    public ServerManager serverManager(ConfigRepository repo, ExecutorService forwardExecutor,
                                       PluginPathResolver pathResolver) {
        return new ServerManager(repo.getForwardRuleRepository(), repo.getCertificateInfoDao(),
                forwardExecutor, pathResolver);
    }

    @Bean
    public AdminController adminController(ServerManager manager, ConfigRepository repo) {
        return new AdminController(manager, repo);
    }

    /** 初始化证书加解密服务并注册到全局持有器（供插件默认方法使用） */
    @Bean
    public CryptoService cryptoService(ConfigRepository repo) {
        CryptoDeviceClientFactory factory = new CryptoDeviceClientFactory();
        factory.register(new UnsupportedSigningClient());
        factory.register(new UnsupportedEncryptionClient());
        CryptoService service = new CryptoServiceImpl(repo.getCertificateInfoDao(), factory);
        CryptoServiceRegistry.setInstance(service);
        return service;
    }
}
