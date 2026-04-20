package core;

import model.PortConfig;
import model.ServerInstance;
import netty.TcpServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ServerManager {

    // port -> instance
    private final ConcurrentHashMap<Integer, ServerInstance> servers = new ConcurrentHashMap<>();

    private final PluginManager pluginManager = new PluginManager();

    // =========================
    // 启动
    // =========================
    public synchronized void start(PortConfig config) throws Exception {

        int port = config.port;

        if (servers.containsKey(port)) {
            throw new RuntimeException("端口已存在: " + port);
        }

        // 1. 加载插件
        PluginManager.LoadedPlugin lp = pluginManager.load(config);

        PluginHolder holder = new PluginHolder(lp.plugin);

        // 2. 启动Netty
        TcpServer server = new TcpServer(port);
        server.start(PipelineFactory.build(config, holder));

        // 3. 注册
        ServerInstance instance = new ServerInstance();
        instance.port = port;
        instance.server = server;
        instance.holder = holder;
        instance.running = true;
        instance.startTime = System.currentTimeMillis();

        servers.put(port, instance);

        System.out.println("启动成功: " + port);
    }

    // =========================
    // 停止单端口
    // =========================
    public synchronized void stop(int port) {

        ServerInstance instance = servers.remove(port);

        if (instance == null) {
            System.out.println("端口不存在: " + port);
            return;
        }

        try {
            instance.server.stop();
        } catch (Exception e) {
            e.printStackTrace();
        }

        instance.running = false;

        // 释放插件引用（防止ClassLoader泄漏）
        instance.holder.set(null);

        System.out.println("停止成功: " + port);
    }

    // =========================
    // 停止全部
    // =========================
    public synchronized void stopAll() {

        for (Integer port : new ArrayList<>(servers.keySet())) {
            stop(port);
        }

        System.out.println("全部端口已停止");
    }

    // =========================
    // 热更新（不停端口）
    // =========================
    public synchronized void hotUpdate(PortConfig config) throws Exception {

        int port = config.port;

        ServerInstance instance = servers.get(port);

        if (instance == null) {
            throw new RuntimeException("端口不存在: " + port);
        }

        PluginManager.LoadedPlugin lp = pluginManager.load(config);

        instance.holder.set(lp.plugin);

        System.out.println("热更新完成: " + port);
    }

    // =========================
    // 查询单个
    // =========================
    public ServerInstance get(int port) {
        return servers.get(port);
    }

    // =========================
    // 列表
    // =========================
    public List<ServerInstance> list() {
        return new ArrayList<>(servers.values());
    }

    // =========================
    // 状态信息（简单统计）
    // =========================
    public List<Map<String, Object>> stats() {

        List<Map<String, Object>> list = new ArrayList<>();

        long now = System.currentTimeMillis();

        for (ServerInstance s : servers.values()) {

            Map<String, Object> m = new HashMap<>();

            m.put("port", s.port);
            m.put("running", s.running);

            long uptime = now - s.startTime;
            m.put("uptime_ms", uptime);
            m.put("uptime_sec", uptime / 1000);

            list.add(m);
        }

        return list;
    }
}
