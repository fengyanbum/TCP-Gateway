package api;

import core.ServerManager;
import model.PortConfig;
import repository.ConfigRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AdminController {

    private final ServerManager manager;
    private final ConfigRepository repo;

    public AdminController(ServerManager manager,ConfigRepository repo) {
        this.manager = manager;
        this.repo = repo;
    }

    // =========================
    // 保存
    // =========================
    public String save(PortConfig config) {
        try {

            validate(config);

            repo.saveOrUpdate(config);

            return ok("save success");

        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    // =========================
    // 启动
    // =========================
    public String start(List<Integer> ports) {

        int success = 0;
        int reload = 0;
        int fail = 0;

        try {

            List<PortConfig> configs;

            // ===== 全量 =====
            if (ports == null) {
                configs = repo.findAllEnabled();
            } else {
                configs = new ArrayList<>();
                for (Integer p : ports) {
                    PortConfig c = repo.findByPort(p);
                    if (c != null) {
                        configs.add(c);
                    }
                }
            }

            for (PortConfig config : configs) {

                try {

                    // ⭐ 已存在 → reload
                    if (manager.get(config.port) != null) {
                        manager.hotUpdate(config);
                        reload++;
                    } else {
                        manager.start(config);
                        success++;
                    }

                } catch (Exception e) {
                    fail++;
                    e.printStackTrace();
                }
            }

            return ok("start success=" + success + ", reload=" + reload + ", fail=" + fail);

        } catch (Exception e) {
            return fail(e.getMessage());
        }

    }

    // =========================
    // 停止
    // =========================
    public String stop(List<Integer> ports) {

        int success = 0;
        int skip = 0;

        try {

            // ===== 全量 =====
            if (ports == null) {
                manager.stopAll();
                return ok("stopAll success");
            }

            for (Integer p : ports) {

                if (manager.get(p) == null) {
                    skip++;
                    continue;
                }

                try {
                    manager.stop(p);
                    success++;
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            return ok("stop success=" + success + ", skip=" + skip);

        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    // =========================
    // 热更新
    // =========================
    public String update(PortConfig config) {

        try {

            if (config == null || config.port <= 0) {
                return fail("port非法");
            }

            // ⭐ 保存到DB
            repo.saveOrUpdate(config);

            // ⭐ 不存在 → 直接启动
            if (manager.get(config.port) == null) {

                manager.start(config);
                return ok("update -> created & started");

            } else {

                manager.hotUpdate(config);
                return ok("update success");
            }

        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    // =========================
    // 查询
    // =========================
    public List<Map<String, Object>> list() {
        return manager.stats();
    }

    // =========================
    // 参数校验
    // =========================
    private void validate(PortConfig config) {

        if (config.port <= 0) {
            throw new RuntimeException("port非法");
        }

        if (config.jarPath == null || config.jarPath.isEmpty()) {
            throw new RuntimeException("jarPath不能为空");
        }

        if (config.className == null || config.className.isEmpty()) {
            throw new RuntimeException("className不能为空");
        }
    }

    // =========================
    // 返回格式
    // =========================
    private String ok(String msg) {
        return "{\"code\":0,\"msg\":\"" + msg + "\"}";
    }

    private String fail(String msg) {
        return "{\"code\":-1,\"msg\":\"" + msg + "\"}";
    }
}

