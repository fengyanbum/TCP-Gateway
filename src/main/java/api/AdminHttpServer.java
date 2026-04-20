package api;

import com.alibaba.fastjson2.JSON;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import model.PortConfig;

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

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/start", this::startHandler);
        server.createContext("/stop", this::stopHandler);
        server.createContext("/update", this::updateHandler);
        server.createContext("/list", this::listHandler);

        server.start();

        System.out.println("HTTP管理端启动: " + port);
    }

    // =========================
    private void startHandler(HttpExchange exchange) {
        try {
            List<Integer> ports = parsePorts(exchange);
            write(exchange, controller.start(ports));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void stopHandler(HttpExchange exchange) {
        try {
            List<Integer> ports = parsePorts(exchange);
            write(exchange, controller.stop(ports));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void updateHandler(HttpExchange exchange) {
        try {
            PortConfig config = parse(exchange);
            write(exchange, controller.update(config));
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    private void listHandler(HttpExchange exchange) {
        try {
            String json = JSON.toJSONString(controller.list());
            write(exchange, json);
        } catch (Exception e) {
            write(exchange, error(e));
        }
    }

    // =========================
    private List<Integer> parsePorts(HttpExchange exchange) {

        String query = exchange.getRequestURI().getQuery();

        if (query == null || !query.contains("port=")) {
            return null; // ⭐ 表示全量
        }

        String portsStr = query.replace("port=", "").trim();

        if (portsStr.isEmpty()) {
            return null;
        }

        String[] arr = portsStr.split(",");

        List<Integer> list = new ArrayList<>();

        for (String s : arr) {
            list.add(Integer.parseInt(s.trim()));
        }

        return list;
    }

    private PortConfig parse(HttpExchange exchange) throws Exception {
        InputStream in = exchange.getRequestBody();
        byte[] bytes = in.readAllBytes();
        return JSON.parseObject(new String(bytes, StandardCharsets.UTF_8), PortConfig.class);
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