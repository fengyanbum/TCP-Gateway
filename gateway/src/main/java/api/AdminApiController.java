package api;

import com.alibaba.fastjson2.JSON;
import model.PortConfig;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import plugin.ForwardRule;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理 API（Spring MVC）：端口生命周期 + url 转发规则 CRUD。
 * 路由与响应结构与原实现一致；业务委托给 {@link AdminController}。
 */
@RestController
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8")
public class AdminApiController {

    private final AdminController controller;

    public AdminApiController(AdminController controller) {
        this.controller = controller;
    }

    @GetMapping("/start")
    public String start(@RequestParam(value = "port", required = false) String port) {
        return controller.start(parsePorts(port));
    }

    @GetMapping("/stop")
    public String stop(@RequestParam(value = "port", required = false) String port) {
        return controller.stop(parsePorts(port));
    }

    @PostMapping("/update")
    public String update(@RequestBody String body) {
        return controller.update(JSON.parseObject(body, PortConfig.class));
    }

    @GetMapping("/list")
    public String list() {
        return JSON.toJSONString(controller.list());
    }

    /** 彻底卸载：停止端口、释放插件 JAR、删除端口配置 */
    @DeleteMapping("/port/{port}")
    public String uninstall(@PathVariable int port) {
        return controller.uninstall(port);
    }

    // ===== 转发规则 CRUD =====

    @PostMapping("/rule/add")
    public String ruleAdd(@RequestBody String body) {
        return controller.addRule(JSON.parseObject(body, ForwardRule.class));
    }

    @PostMapping("/rule/update")
    public String ruleUpdate(@RequestBody String body) {
        return controller.updateRule(JSON.parseObject(body, ForwardRule.class));
    }

    @DeleteMapping("/rule/delete/{id}")
    public String ruleDelete(@PathVariable long id) {
        return controller.deleteRule(id);
    }

    @GetMapping("/rule/list")
    public String ruleList(@RequestParam int port) {
        return controller.listRules(port);
    }

    /** 无 port 参数表示全量；多个端口以逗号分隔 */
    private List<Integer> parsePorts(String port) {
        if (port == null || port.isEmpty()) return null;
        List<Integer> list = new ArrayList<>();
        for (String s : port.split(",")) {
            list.add(Integer.parseInt(s.trim()));
        }
        return list;
    }
}
