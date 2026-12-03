package api;

import Util.DefaultParam;
import com.alibaba.fastjson2.JSON;
import core.ForwardRuleRepository;
import core.ServerManager;
import model.PortConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import plugin.ForwardRule;
import repository.ConfigRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 管理 API 业务层：端口生命周期 + url 转发规则 CRUD。
 */
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    private final ServerManager manager;
    private final ConfigRepository repo;
    private final ForwardRuleRepository ruleRepo;

    public AdminController(ServerManager manager, ConfigRepository repo) {
        this.manager = manager;
        this.repo = repo;
        this.ruleRepo = repo.getForwardRuleRepository();
    }

    // ========================= 端口管理 =========================

    public String save(PortConfig config) {
        try {
            validate(config);
            repo.getPortConfigDao().saveOrUpdate(config);
            return ok("save success");
        } catch (Exception e) {
            log.error("保存端口配置失败", e);
            return fail(e.getMessage());
        }
    }

    public String start(List<Integer> ports) {
        int success = 0, reload = 0, fail = 0;
        try {
            List<PortConfig> configs;
            if (ports == null) {
                configs = repo.getPortConfigDao().findAllEnabled();
            } else {
                configs = new ArrayList<>();
                for (Integer p : ports) {
                    PortConfig c = repo.getPortConfigDao().findByPort(p);
                    if (c != null) configs.add(c);
                }
            }
            for (PortConfig config : configs) {
                try {
                    if (manager.get(config.port) != null) {
                        manager.hotUpdate(config);
                        reload++;
                    } else {
                        manager.start(config);
                        success++;
                    }
                } catch (Exception e) {
                    fail++;
                    log.error("启动端口失败: {}", config.port, e);
                }
            }
            return ok("start success=" + success + ", reload=" + reload + ", fail=" + fail);
        } catch (Exception e) {
            log.error("批量启动端口失败", e);
            return fail(e.getMessage());
        }
    }

    public String stop(List<Integer> ports) {
        int success = 0, skip = 0;
        try {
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
                    log.error("停止端口失败: {}", p, e);
                }
            }
            return ok("stop success=" + success + ", skip=" + skip);
        } catch (Exception e) {
            log.error("批量停止端口失败", e);
            return fail(e.getMessage());
        }
    }

    public String update(PortConfig config) {
        try {
            if (config == null || config.port <= 0) {
                return fail("port非法");
            }
            repo.getPortConfigDao().saveOrUpdate(config);
            if (manager.get(config.port) == null) {
                manager.start(config);
                return ok("update -> created & started");
            } else {
                manager.hotUpdate(config);
                return ok("update success");
            }
        } catch (Exception e) {
            log.error("更新端口配置失败: {}", config.port, e);
            return fail(e.getMessage());
        }
    }

    public List<Map<String, Object>> list() {
        return manager.stats();
    }

    // ========================= 转发规则管理 =========================

    public String addRule(ForwardRule rule) {
        try {
            if (rule == null || rule.port <= 0 || rule.receiveUrl == null || rule.receiveUrl.isEmpty()) {
                return fail("port/receiveUrl不能为空");
            }
            if (rule.targets == null || rule.targets.isEmpty()) {
                return fail("targets不能为空");
            }
            long id = ruleRepo.save(rule);
            return ok("rule add success, id=" + id);
        } catch (Exception e) {
            log.error("新增转发规则失败", e);
            return fail(e.getMessage());
        }
    }

    public String updateRule(ForwardRule rule) {
        try {
            if (rule == null || rule.id <= 0) {
                return fail("id非法");
            }
            ruleRepo.save(rule);
            return ok("rule update success");
        } catch (Exception e) {
            log.error("更新转发规则失败: {}", rule.id, e);
            return fail(e.getMessage());
        }
    }

    public String deleteRule(long id) {
        try {
            ruleRepo.delete(id);
            return ok("rule delete success");
        } catch (Exception e) {
            log.error("删除转发规则失败: {}", id, e);
            return fail(e.getMessage());
        }
    }

    public String listRules(int port) {
        try {
            return JSON.toJSONString(ruleRepo.findAllByPort(port));
        } catch (Exception e) {
            log.error("查询转发规则失败: {}", port, e);
            return fail(e.getMessage());
        }
    }

    // ========================= 参数校验 =========================

    private void validate(PortConfig config) {
        if (config.port <= 0) throw new RuntimeException("port非法");
        if (config.jarPath == null || config.jarPath.isEmpty()) throw new RuntimeException("jarPath不能为空");
        if (config.className == null || config.className.isEmpty()) throw new RuntimeException("className不能为空");
    }

    // ========================= 返回格式 =========================

    private String ok(String msg) {
        return "{\"code\":" + DefaultParam.HTTP_CODE.SUCCESS + ",\"msg\":\"" + msg + "\"}";
    }

    private String fail(String msg) {
        return "{\"code\":" + DefaultParam.HTTP_CODE.ERROR + ",\"msg\":\"" + msg + "\"}";
    }
}
