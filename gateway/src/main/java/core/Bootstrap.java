package core;

import api.AdminController;
import api.AdminHttpServer;
import model.PortConfig;
import plugin.CryptoService;
import plugin.CryptoServiceRegistry;
import repository.CertificateInfoDao;
import repository.ConfigRepository;
import repository.SqliteConfigRepository;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Bootstrap {

    public static void main(String[] args) throws Exception {

        // 使用SQLite实现（自动创建数据库和表）
        String dbPath = args.length > 0 ? args[0] : "data/tcp_gateway.db";
        ConfigRepository repo = new SqliteConfigRepository(dbPath);

        // 证书统一管理：构造厂商路由工厂 → 注册设备客户端（含占位实现）→ 注册 CryptoService
        CryptoDeviceClientFactory cryptoFactory = new CryptoDeviceClientFactory();
        cryptoFactory.register(new UnsupportedSigningClient());
        cryptoFactory.register(new UnsupportedEncryptionClient());
        CertificateInfoDao certDao = repo.getCertificateInfoDao();
        CryptoService cryptoService = new CryptoServiceImpl(certDao, cryptoFactory);
        CryptoServiceRegistry.setInstance(cryptoService);

        // v2 转发：转发扇出线程池（全局单例，供 PluginContextImpl 使用）
        ExecutorService forwardExecutor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "forward-");
            t.setDaemon(true);
            return t;
        });

        ServerManager manager = new ServerManager(repo.getServerGroupRepository(), forwardExecutor);

        AdminController controller = new AdminController(manager, repo);

        // ⭐ 自动恢复
        for (PortConfig config : repo.getPortConfigDao().findAllEnabled()) {
            try {
                manager.start(config);
            } catch (Exception e) {
                System.err.println("端口恢复失败: " + config.port);
                e.printStackTrace();
            }
        }

        new AdminHttpServer(controller).start(9000);
    }
}
