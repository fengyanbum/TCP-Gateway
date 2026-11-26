package core;

import plugin.ForwardResult;
import plugin.ForwardStrategy;
import plugin.ServerGroup;
import plugin.ServerNode;
import plugin.TcpPlugin;
import plugin.PluginContext;
import plugin.CryptoServiceRegistry;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicReferenceArray;

import model.PortConfig;

/**
 * 插件转发上下文实现。
 * <p>
 * - forward：按组名取出服务器组，对所有节点并行扇出；传输层失败置 503，
 *   成功时由 plugin.resolveStatusCode 决定状态码；最后按策略聚合。
 * - 单实例绑定一个插件（由 ServerManager 在加载/热更新时创建并注入 plugin.init(ctx)），
 *   因此 forward 内可调用该插件的 resolveStatusCode / isSuccess。
 */
public class PluginContextImpl implements PluginContext {

    private final ServerGroupRepository repository;
    private final ExecutorService executor;
    private final TcpPlugin plugin;
    private final PortConfig portConfig;

    public PluginContextImpl(ServerGroupRepository repository, ExecutorService executor, TcpPlugin plugin, PortConfig portConfig) {
        this.repository = repository;
        this.executor = executor;
        this.plugin = plugin;
        this.portConfig = portConfig;
    }

    @Override
    public ForwardResult forward(String groupName, byte[] payload, ForwardStrategy strategy, long timeoutMs) {
        ServerGroup group;
        try {
            group = repository.findByName(groupName);
        } catch (Exception e) {
            return new ForwardResult(503, null, "group:" + groupName, 0, false);
        }
        if (group == null || group.nodes == null || group.nodes.isEmpty()) {
            return new ForwardResult(503, null, "group:" + groupName, 0, false);
        }
        long perNodeTimeout = timeoutMs > 0 ? timeoutMs
                : (group.defaultTimeoutMs > 0 ? group.defaultTimeoutMs : 3000);

        int n = group.nodes.size();
        AtomicReferenceArray<ForwardResult> resultArr = new AtomicReferenceArray<>(n);
        AtomicIntegerArray arrivalSeq = new AtomicIntegerArray(n);
        for (int i = 0; i < n; i++) {
            arrivalSeq.set(i, -1); // -1 表示尚未到达
        }
        AtomicInteger arrivalCount = new AtomicInteger(0);
        List<CompletableFuture<ForwardResult>> futures = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            final ServerNode nd = group.nodes.get(i);
            final int idx = i;
            long nodeTimeout = nd.timeoutMs > 0 ? nd.timeoutMs : perNodeTimeout;
            // 结果收集写入任务体内：future 完成即保证 resultArr/arrivalSeq 对读取端可见（happens-before 链）
            futures.add(CompletableFuture.supplyAsync(() -> {
                ForwardResult r = forwardOne(nd, payload, nodeTimeout);
                resultArr.set(idx, r);
                arrivalSeq.set(idx, arrivalCount.getAndIncrement());
                return r;
            }, executor));
        }

        return aggregate(strategy, futures, resultArr, arrivalSeq, n, perNodeTimeout);
    }

    /**
     * 端口级默认转发：使用 PortConfig.forwardStrategy / PortConfig.forwardTimeoutMs。
     * 插件在 handle() 内可直接 ctx.forward(group, payload)，无需每次显式传策略与超时。
     */
    @Override
    public ForwardResult forward(String groupName, byte[] payload) {
        ForwardStrategy strategy = ForwardStrategy.fromCode(portConfig != null ? portConfig.forwardStrategy : 1);
        long timeoutMs = (portConfig != null && portConfig.forwardTimeoutMs > 0)
                ? portConfig.forwardTimeoutMs : 3000;
        return forward(groupName, payload, strategy, timeoutMs);
    }

    @Override
    public ServerGroup getGroup(String name) {
        try {
            return repository.findByName(name);
        } catch (Exception e) {
            return null;
        }
    }

    // ===== 托管加解密 / 加验签（按编号，网关自动读证书并调设备） =====

    @Override
    public byte[] sign(long certId, byte[] msg) throws Exception {
        return CryptoServiceRegistry.getInstance().sign(certId, msg);
    }

    @Override
    public byte[] decrypt(long certId, byte[] msg) throws Exception {
        return CryptoServiceRegistry.getInstance().decrypt(certId, msg);
    }

    @Override
    public byte[] encrypt(long certId, byte[] msg) throws Exception {
        return CryptoServiceRegistry.getInstance().encrypt(certId, msg);
    }

    @Override
    public boolean verify(long certId, byte[] msg) throws Exception {
        return CryptoServiceRegistry.getInstance().verify(certId, msg);
    }

    // ============ 单节点转发 ============
    private ForwardResult forwardOne(ServerNode node, byte[] payload, long timeoutMs) {
        long start = System.currentTimeMillis();
        String target = node.host + ":" + node.port;
        Socket socket = null;
        try {
            socket = new Socket();
            int soTimeout = (int) Math.min(timeoutMs, Integer.MAX_VALUE);
            socket.connect(new InetSocketAddress(node.host, node.port), soTimeout);
            socket.setSoTimeout(soTimeout);
            OutputStream os = socket.getOutputStream();
            os.write(payload);
            os.flush();
            // 关闭写半连接，显式告知后端请求报文已发送完毕（EOF），
            // 否则后端若等待读取直至超时才会响应，会导致 readFully 阻塞到 soTimeout
            socket.shutdownOutput();
            InputStream is = socket.getInputStream();
            byte[] body = readFully(is, MAX_RESPONSE_BYTES);
            long elapsed = System.currentTimeMillis() - start;
            int code = (body == null || body.length == 0)
                    ? plugin.resolveStatusCode(null)
                    : plugin.resolveStatusCode(body);
            boolean success = plugin.isSuccess(code);
            return new ForwardResult(code, body, target, elapsed, success);
        } catch (Exception e) {
            return new ForwardResult(503, null, target, System.currentTimeMillis() - start, false);
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** 单节点响应体上限，防止异常/恶意后端返回无限流拖死转发线程 */
    private static final int MAX_RESPONSE_BYTES = 10 * 1024 * 1024;

    private byte[] readFully(InputStream is, int maxBytes) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        int total = 0;
        while ((n = is.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                throw new java.io.IOException("response too large: exceeds " + maxBytes + " bytes");
            }
            bos.write(buf, 0, n);
        }
        byte[] r = bos.toByteArray();
        return r.length == 0 ? null : r;
    }

    // ============ 聚合 ============
    // 结果已收集进 resultArr（按节点下标），arrivalSeq 记录到达顺序（-1=未到达）。
    // 读取端经由 allOf/anyOf.get() 的完成建立 happens-before，安全读取 resultArr/arrivalSeq。
    private ForwardResult aggregate(ForwardStrategy strategy,
                                    List<CompletableFuture<ForwardResult>> futures,
                                    AtomicReferenceArray<ForwardResult> resultArr,
                                    AtomicIntegerArray arrivalSeq,
                                    int n, long timeoutMs) {
        try {
            switch (strategy) {
                case FIRST_RESPONSE:
                    return firstArrived(futures, resultArr, arrivalSeq, n, timeoutMs);
                case LAST_RESPONSE:
                    return lastArrived(futures, resultArr, arrivalSeq, n, timeoutMs);
                case FIRST_SUCCESS:
                    return firstMatch(futures, resultArr, arrivalSeq, n, timeoutMs, true);
                case FIRST_FAILURE:
                    return firstMatch(futures, resultArr, arrivalSeq, n, timeoutMs, false);
                default:
                    return firstArrived(futures, resultArr, arrivalSeq, n, timeoutMs);
            }
        } catch (Exception e) {
            return fallback(resultArr, arrivalSeq, n, true);
        }
    }

    private ForwardResult firstArrived(List<CompletableFuture<ForwardResult>> futures,
                                       AtomicReferenceArray<ForwardResult> resultArr,
                                       AtomicIntegerArray arrivalSeq, int n, long timeoutMs) throws Exception {
        try {
            CompletableFuture<Object> any = CompletableFuture.anyOf(futures.toArray(new CompletableFuture[0]));
            ForwardResult first = (ForwardResult) any.get(timeoutMs, TimeUnit.MILLISECONDS);
            cancelOthers(futures);
            return first;
        } catch (Exception e) {
            return fallback(resultArr, arrivalSeq, n, true);
        }
    }

    private ForwardResult lastArrived(List<CompletableFuture<ForwardResult>> futures,
                                      AtomicReferenceArray<ForwardResult> resultArr,
                                      AtomicIntegerArray arrivalSeq, int n, long timeoutMs) {
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            // 超时也尽量返回已到达的最后一个
        }
        // 取到达序号最大（最晚到达）的结果
        int lastIdx = -1;
        int lastSeq = -1;
        for (int i = 0; i < n; i++) {
            int seq = arrivalSeq.get(i);
            if (seq >= 0 && seq > lastSeq) {
                lastSeq = seq;
                lastIdx = i;
            }
        }
        if (lastIdx < 0) return fallback(resultArr, arrivalSeq, n, true);
        return resultArr.get(lastIdx);
    }

    private ForwardResult firstMatch(List<CompletableFuture<ForwardResult>> futures,
                                     AtomicReferenceArray<ForwardResult> resultArr,
                                     AtomicIntegerArray arrivalSeq, int n, long timeoutMs, boolean wantSuccess) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        int bestIdx = -1;
        int bestSeq = Integer.MAX_VALUE;
        while (System.currentTimeMillis() < deadline) {
            for (int i = 0; i < n; i++) {
                int seq = arrivalSeq.get(i);
                if (seq < 0) continue; // 尚未到达
                ForwardResult r = resultArr.get(i);
                if (r != null && r.success == wantSuccess && seq < bestSeq) {
                    bestSeq = seq;
                    bestIdx = i;
                }
            }
            if (bestIdx >= 0) {
                cancelOthers(futures);
                return resultArr.get(bestIdx);
            }
            // 全部到达仍无匹配则退出轮询
            boolean allArrived = true;
            for (int i = 0; i < n; i++) {
                if (arrivalSeq.get(i) < 0) {
                    allArrived = false;
                    break;
                }
            }
            if (allArrived) break;
            Thread.sleep(5);
        }
        return fallback(resultArr, arrivalSeq, n, wantSuccess);
    }

    private ForwardResult fallback(AtomicReferenceArray<ForwardResult> resultArr,
                                   AtomicIntegerArray arrivalSeq, int n, boolean wantSuccess) {
        ForwardResult earliestSuccess = null, earliestFail = null;
        int successSeq = Integer.MAX_VALUE, failSeq = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int seq = arrivalSeq.get(i);
            if (seq < 0) continue; // 尚未到达
            ForwardResult r = resultArr.get(i);
            if (r == null) continue;
            if (r.success) {
                if (seq < successSeq) {
                    successSeq = seq;
                    earliestSuccess = r;
                }
            } else {
                if (seq < failSeq) {
                    failSeq = seq;
                    earliestFail = r;
                }
            }
        }
        if (wantSuccess) {
            // 优先最早成功；无成功 → 取最早失败；仍无 → 503/body=null
            return earliestSuccess != null ? earliestSuccess : (earliestFail != null ? earliestFail : nullResult());
        } else {
            // FIRST_FAILURE：优先最早失败；无失败 → 取最早成功；仍无 → 503/body=null
            // （原实现错误地优先返回成功，与 FIRST_FAILURE 语义相反，已修正）
            return earliestFail != null ? earliestFail : (earliestSuccess != null ? earliestSuccess : nullResult());
        }
    }

    private ForwardResult nullResult() {
        return new ForwardResult(503, null, null, 0, false);
    }

    private void cancelOthers(List<CompletableFuture<ForwardResult>> futures) {
        for (CompletableFuture<ForwardResult> f : futures) {
            f.cancel(true);
        }
    }
}
