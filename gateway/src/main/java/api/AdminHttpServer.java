package api;

import com.alibaba.fastjson2.JSON;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import model.PortConfig;
import plugin.ServerGroup;
import Util.DefaultParam;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class AdminHttpServer {

    private final AdminController controller;

    public AdminHttpServer(AdminController controller) {
        this.controller = controller;
    }

    public void start(int port) throws Exception {

        HttpServer server = HttpServer.create(
                new InetSocketAddress(DefaultParam.HTTP_ADMIN.BIND_ADDRESS, port), 0);

        server.createContext(DefaultParam.API_PATH.START, this::startHandler);
        server.createContext(DefaultParam.API_PATH.STOP, this::stopHandler);
        server.createContext(DefaultParam.API_PATH.UPDATE, this::updateHandler);
        server.createContext(DefaultParam.API_PATH.LIST, this::listHandler);
        // v2 转发：服务器组管理
        server.createContext(DefaultParam.API_PATH.GROUP_ADD, this::groupAddHandler);
        server.createContext(DefaultParam.API_PATH.GROUP_UPDATE, this::groupUpdateHandler);
        server.createContext(DefaultParam.API_PATH.GROUP_DELETE, this::groupDeleteHandler);
        server.createContext(DefaultParam.API_PATH.GROUP_LIST, this::groupListHandler);

        server.start();

        System.out.println("HTTP管理端启动: " + port + " (bind=" + DefaultParam.HTTP_ADMIN.BIND_ADDRESS + ")");
    }

    // =========================
    private void startHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            List<Integer> ports = parsePorts(exchange);
            write(exchange, controller.start(ports));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void stopHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            List<Integer> ports = parsePorts(exchange);
            write(exchange, controller.stop(ports));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void updateHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            PortConfig config = parse(exchange, PortConfig.class);
            write(exchange, controller.update(config));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void listHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            String json = JSON.toJSONString(controller.list());
            write(exchange, json);
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    // v2 转发：服务器组管理路由
    private void groupAddHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            ServerGroup group = parse(exchange, ServerGroup.class);
            write(exchange, controller.addGroup(group));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void groupUpdateHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            ServerGroup group = parse(exchange, ServerGroup.class);
            write(exchange, controller.updateGroup(group));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void groupDeleteHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            String name = extractParam(exchange.getRequestURI().getQuery(), "name");
            write(exchange, controller.deleteGroup(name));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void groupListHandler(HttpExchange exchange) {
        if (!checkAuth(exchange)) return;
        try {
            write(exchange, controller.listGroups());
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    // =========================
    // 令牌鉴权：ADMIN_TOKEN 非空时，请求须通过 token 查询参数或 X-Admin-Token 头携带正确令牌
    private boolean checkAuth(HttpExchange exchange) {
        String expected = DefaultParam.HTTP_ADMIN.ADMIN_TOKEN;
        if (expected == null || expected.isEmpty()) {
            return true; // 未配置令牌，向后兼容（便于本地调试）
        }
        String token = exchange.getRequestURI().getQuery() != null
                ? extractParam(exchange.getRequestURI().getQuery(), "token")
                : null;
        if (token == null) {
            token = exchange.getRequestHeaders().getFirst("X-Admin-Token");
        }
        if (token == null || !token.equals(expected)) {
            try {
                byte[] body = "{\"code\":-1,\"msg\":\"forbidden\"}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(403, body.length);
                exchange.getResponseBody().write(body);
                exchange.getResponseBody().close();
            } catch (Exception ignored) {
            }
            return false;
        }
        return true;
    }

    // =========================
    private List<Integer> parsePorts(HttpExchange exchange) {

        String query = exchange.getRequestURI().getQuery();

        if (query == null || !query.contains("port=")) {
            return null; // ⭐ 表示全量
        }

        // ⭐ 按 & 拆分后仅取 port= 参数的值，避免误吞其它参数
        String portsStr = extractParam(query, "port");

        if (portsStr == null || portsStr.isEmpty()) {
            return null;
        }

        String[] arr = portsStr.split(",");

        List<Integer> list = new ArrayList<>();

        for (String s : arr) {
            list.add(Integer.parseInt(s.trim()));
        }

        return list;
    }

    // 从 query 字符串中按 key= 提取第一个匹配参数值（已 URL decode）
    private String extractParam(String query, String key) {
        if (query == null) return null;
        String prefix = key + "=";
        for (String part : query.split("&")) {
            if (part.startsWith(prefix)) {
                try {
                    return java.net.URLDecoder.decode(part.substring(prefix.length()), StandardCharsets.UTF_8.name());
                } catch (Exception e) {
                    return part.substring(prefix.length());
                }
            }
        }
        return null;
    }

    private <T> T parse(HttpExchange exchange, Class<T> clazz) throws Exception {
        InputStream in = exchange.getRequestBody();
        byte[] bytes = in.readAllBytes();
        return JSON.parseObject(new String(bytes, StandardCharsets.UTF_8), clazz);
    }

    // 返回值写入
    private void write(HttpExchange exchange, String resp) {
        try {
            byte[] data = resp.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, data.length);
            OutputStream os = exchange.getResponseBody();
            os.write(data);
            os.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String error(Exception e) {
        return "{\"code\":-1,\"msg\":\"" + e.getMessage() + "\"}";
    }
}
