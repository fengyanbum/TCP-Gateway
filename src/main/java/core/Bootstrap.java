package core;

// core/Bootstrap.java
import api.AdminController;
import api.AdminHttpServer;
import model.PortConfig;
import repository.ConfigRepository;

import java.util.List;
import java.util.concurrent.locks.LockSupport;
public class Bootstrap {

    public static void main(String[] args) throws Exception {

        ServerManager manager = new ServerManager();
        ConfigRepository repo = null; // 你实现

        AdminController controller = new AdminController(manager, repo);

        // ⭐ 自动恢复
        for (PortConfig config : repo.findAllEnabled()) {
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
