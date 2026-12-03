package core;

import model.PortConfig;
import model.ServerInstance;
import netty.TcpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import repository.CertificateInfoDao;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

public class ServerManager {

    private static final Logger log = LoggerFactory.getLogger(ServerManager.class);

    // port -> instance
    private final ConcurrentHashMap<Integer, ServerInstance> servers = new ConcurrentHashMap<>();

    private final PluginManager pluginManager = new PluginManager();

    // 转发规则仓储 + 证书 DAO + 转发执行器
    private final ForwardRuleRepository ruleRepo;
    private final CertificateInfoDao certDao;
    private final ExecutorService forwardExecutor;

    public ServerManager(ForwardRuleRepository ruleRepo, CertificateInfoDao certDao, ExecutorService forwardExecutor) {
        this.ruleRepo = ruleRepo;
        this.certDao = certDao;
        this.forwardExecutor = forwardExecutor;
    }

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

        // 2. 创建转发上下文并注入插件（v2）：插件在 init 中保存 ctx，供 handle() 内 ctx.forward 使用
        PluginContextImpl ctx = new PluginContextImpl(ruleRepo, certDao, forwardExecutor, lp.plugin, config);
        lp.plugin.init(ctx);

        PluginHolder holder = new PluginHolder(lp.plugin, lp.classLoader, ctx);

        // 3. 启动Netty
        TcpServer server = new TcpServer(port);
        server.start(PipelineFactory.build(config, holder, ctx));

        // 4. 注册
        ServerInstance instance = new ServerInstance();
        instance.port = port;
        instance.server = server;
        instance.holder = holder;
        instance.classLoader = lp.classLoader;
        instance.running = true;
        instance.startTime = System.currentTimeMillis();

        servers.put(port, instance);

        log.info("端口启动成功: {}", port);
    }

    // =========================
    // 停止单端口
    // =========================
    public synchronized void stop(int port) {

        ServerInstance instance = servers.remove(port);

        if (instance == null) {
            log.warn("端口不存在: {}", port);
            return;
        }

        try {
            instance.server.stop();
        } catch (Exception e) {
            log.error("停止端口异常: {}", port, e);
        }

        instance.running = false;

        // 释放插件引用并关闭旧 ClassLoader（防止元空间 / JAR 文件句柄泄漏）
        ClassLoader oldLoader = instance.holder.clearAndGetLoader();
        instance.classLoader = null;
        PluginHolder.closeQuietly(oldLoader);

        log.info("端口停止成功: {}", port);
    }

    // =========================
    // 停止全部
    // =========================
    public synchronized void stopAll() {

        for (Integer port : new ArrayList<>(servers.keySet())) {
            stop(port);
        }

        log.info("全部端口已停止");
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

        // 替换插件引用与转发上下文，回收旧 ClassLoader（防止元空间 / JAR 文件句柄泄漏）
        PluginContextImpl ctx = new PluginContextImpl(ruleRepo, certDao, forwardExecutor, lp.plugin, config);
        lp.plugin.init(ctx);
        ClassLoader oldLoader = instance.holder.swap(lp.plugin, lp.classLoader);
        instance.holder.setContext(ctx);
        instance.classLoader = lp.classLoader;
        PluginHolder.closeQuietly(oldLoader);

        log.info("端口热更新完成: {}", port);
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
