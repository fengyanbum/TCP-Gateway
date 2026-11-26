package api;

import com.alibaba.fastjson2.JSON;
import core.ServerGroupRepository;
import core.ServerManager;
import model.PortConfig;
import plugin.ServerGroup;
import repository.ConfigRepository;
import Util.DefaultParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AdminController {

    private final ServerManager manager;
    private final ConfigRepository repo;
    private final ServerGroupRepository groupRepo;

    public AdminController(ServerManager manager, ConfigRepository repo) {
        this.manager = manager;
        this.repo = repo;
        this.groupRepo = repo.getServerGroupRepository();
    }

    // =========================
    // 保存
    // =========================
    public String save(PortConfig config) {
        try {

            validate(config);

            repo.getPortConfigDao().saveOrUpdate(config);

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
                configs = repo.getPortConfigDao().findAllEnabled();
            } else {
                configs = new ArrayList<>();
                for (Integer p : ports) {
                    PortConfig c = repo.getPortConfigDao().findByPort(p);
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
            repo.getPortConfigDao().saveOrUpdate(config);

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
    // 服务器组管理（v2 转发）
    // =========================
    public String addGroup(ServerGroup group) {
        try {
            if (group == null || group.name == null || group.name.isEmpty()) {
                return fail("name不能为空");
            }
            if (group.nodes == null || group.nodes.isEmpty()) {
                return fail("nodes不能为空");
            }
            groupRepo.save(group);
            return ok("group add success");
        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    public String updateGroup(ServerGroup group) {
        try {
            if (group == null || group.name == null || group.name.isEmpty()) {
                return fail("name不能为空");
            }
            ServerGroup existing = groupRepo.findByName(group.name);
            if (existing == null) {
                return fail("组不存在: " + group.name);
            }
            group.id = existing.id;
            groupRepo.update(group);
            return ok("group update success");
        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    public String deleteGroup(String name) {
        try {
            if (name == null || name.isEmpty()) {
                return fail("name不能为空");
            }
            groupRepo.delete(name);
            return ok("group delete success");
        } catch (Exception e) {
            return fail(e.getMessage());
        }
    }

    public String listGroups() {
        try {
            return JSON.toJSONString(groupRepo.findAll());
        } catch (Exception e) {
            return fail(e.getMessage());
        }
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

        // v2 转发校验
        if (config.serverGroupName != null && !config.serverGroupName.isEmpty()) {
            try {
                ServerGroup g = groupRepo.findByName(config.serverGroupName);
                if (g == null) {
                    throw new RuntimeException("serverGroupName 不存在: " + config.serverGroupName);
                }
                if (g.nodes == null || g.nodes.isEmpty()) {
                    throw new RuntimeException("服务器组无节点: " + config.serverGroupName);
                }
            } catch (RuntimeException re) {
                throw re;
            } catch (Exception e) {
                throw new RuntimeException("校验服务器组失败: " + e.getMessage());
            }
            if (config.forwardStrategy < 1 || config.forwardStrategy > 4) {
                throw new RuntimeException("forwardStrategy 须 ∈ [1,4]");
            }
            if (config.forwardTimeoutMs <= 0) {
                throw new RuntimeException("forwardTimeoutMs 须 > 0");
            }
        }
    }

    // =========================
    // 返回格式
    // =========================
    private String ok(String msg) {
        return "{\"code\":" + DefaultParam.HTTP_CODE.SUCCESS + ",\"msg\":\"" + msg + "\"}";
    }

    private String fail(String msg) {
        return "{\"code\":" + DefaultParam.HTTP_CODE.ERROR + ",\"msg\":\"" + msg + "\"}";
    }
}
