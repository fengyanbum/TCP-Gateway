package core;

import model.CertificateInfo;
import model.PortConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import plugin.CryptoServiceRegistry;
import plugin.ForwardResult;
import plugin.ForwardRule;
import plugin.ForwardStrategy;
import plugin.ForwardTarget;
import plugin.HttpRequest;
import plugin.PluginContext;
import plugin.TcpPlugin;
import repository.CertificateInfoDao;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * 插件能力上下文实现（纯底层能力，不含业务决策）。
 * <p>
 * 网关只提供：url 规则匹配、HTTP 转发（单/多目标）、加解密/加验签、证书解析。
 * 是否加密/加签、转发给谁、聚合策略与超时，全部由插件在 handle() 内决定。
 */
public class PluginContextImpl implements PluginContext {

    private static final Logger log = LoggerFactory.getLogger(PluginContextImpl.class);

    private final ForwardRuleRepository ruleRepo;
    private final CertificateInfoDao certDao;
    private final ExecutorService executor;
    private final TcpPlugin plugin;
    private final PortConfig portConfig;

    public PluginContextImpl(ForwardRuleRepository ruleRepo, CertificateInfoDao certDao,
                             ExecutorService executor, TcpPlugin plugin, PortConfig portConfig) {
        this.ruleRepo = ruleRepo;
        this.certDao = certDao;
        this.executor = executor;
        this.plugin = plugin;
        this.portConfig = portConfig;
    }

    // ===== 规则查询 =====

    @Override
    public ForwardRule matchRule(String url) {
        try {
            ForwardRule rule = ruleRepo.match(portConfig != null ? portConfig.port : 0, url);
            if (rule != null) {
                fillCertIds(rule);
            }
            return rule;
        } catch (Exception e) {
            log.warn("规则匹配失败 port={}, url={}", portConfig != null ? portConfig.port : 0, url, e);
            return null;
        }
    }

    @Override
    public List<ForwardRule> listRules() {
        try {
            List<ForwardRule> rules = ruleRepo.findAllByPort(portConfig != null ? portConfig.port : 0);
            for (ForwardRule r : rules) {
                fillCertIds(r);
            }
            return rules;
        } catch (Exception e) {
            log.warn("查询端口转发规则失败 port={}", portConfig != null ? portConfig.port : 0, e);
            return new ArrayList<>();
        }
    }

    /** 把规则里的证书名解析为编号（证书表不区分加解密用途，按名称唯一） */
    private void fillCertIds(ForwardRule rule) {
        if (rule.encryptCertName != null && !rule.encryptCertName.isEmpty()) {
            rule.encryptCertId = resolveCertId(rule.encryptCertName);
        }
        if (rule.signCertName != null && !rule.signCertName.isEmpty()) {
            rule.signCertId = resolveCertId(rule.signCertName);
        }
    }

    @Override
    public long resolveCertId(String certName) {
        if (certName == null || certName.isEmpty()) return 0;
        try {
            java.util.Optional<CertificateInfo> c = certDao.findByCertName(certName);
            return c.map(certificateInfo -> certificateInfo.id).orElse(0L);
        } catch (Exception e) {
            log.warn("证书名称解析失败 certName={}", certName, e);
            return 0;
        }
    }

    // ===== 转发能力 =====

    @Override
    public ForwardResult forward(ForwardRule rule, HttpRequest req, byte[] payload) {
        if (rule == null || rule.targets == null || rule.targets.isEmpty()) {
            return new ForwardResult(503, null, null, 0, false);
        }
        ForwardStrategy strategy = rule.strategy != null ? rule.strategy : ForwardStrategy.FIRST_RESPONSE;
        long timeoutMs = rule.timeoutMs > 0 ? rule.timeoutMs : 3000L;
        return forward(rule, req, payload, strategy, timeoutMs);
    }

    @Override
    public ForwardResult forward(ForwardRule rule, HttpRequest req, byte[] payload,
                                 ForwardStrategy strategy, long timeoutMs) {
        if (rule == null || rule.targets == null || rule.targets.isEmpty()) {
            return new ForwardResult(503, null, null, 0, false);
        }
        return forwardTargets(rule, req, payload, strategy, timeoutMs);
    }

    private ForwardResult forwardTargets(ForwardRule rule, HttpRequest req, byte[] payload,
                                         ForwardStrategy strategy, long timeoutMs) {
        List<ForwardTarget> targets = rule.targets;
        if (targets == null || targets.isEmpty()) {
            return new ForwardResult(503, null, null, 0, false);
        }
        if (targets.size() == 1) {
            return forwardHttpOne(targets.get(0), rule, req, payload, timeoutMs > 0 ? timeoutMs : 3000L);
        }
        ForwardStrategy s = strategy == null ? ForwardStrategy.FIRST_RESPONSE : strategy;
        long perNodeTimeout = timeoutMs > 0 ? timeoutMs : 3000L;

        int n = targets.size();
        AtomicReferenceArray<ForwardResult> resultArr = new AtomicReferenceArray<>(n);
        AtomicIntegerArray arrivalSeq = new AtomicIntegerArray(n);
        for (int i = 0; i < n; i++) {
            arrivalSeq.set(i, -1);
        }
        AtomicInteger arrivalCount = new AtomicInteger(0);
        List<CompletableFuture<ForwardResult>> futures = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            final ForwardTarget target = targets.get(i);
            final int idx = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                ForwardResult r = forwardHttpOne(target, rule, req, payload, perNodeTimeout);
                resultArr.set(idx, r);           // 先写结果，再写序号 → happens-before
                arrivalSeq.set(idx, arrivalCount.getAndIncrement());
                return r;
            }, executor));
        }
        return aggregate(s, futures, resultArr, arrivalSeq, n, perNodeTimeout);
    }

    // ===== 托管加解密 / 加验签 =====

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

    // ============ HTTP 转发（网关统一构造请求 / 解析响应）============

    private static final Set<String> HOP_BY_HOP_HEADERS = new HashSet<>(Arrays.asList(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailer", "transfer-encoding", "upgrade", "proxy-connection"));

    private ForwardResult forwardHttpOne(ForwardTarget target, ForwardRule rule,
                                         HttpRequest req, byte[] payload, long timeoutMs) {
        long start = System.currentTimeMillis();
        String addr = target.host + ":" + target.port;
        Socket socket = null;
        try {
            byte[] request = buildHttpRequest(target, rule, req, payload);
            socket = new Socket();
            int soTimeout = (int) Math.min(timeoutMs, Integer.MAX_VALUE);
            socket.connect(new InetSocketAddress(target.host, target.port), soTimeout);
            socket.setSoTimeout(soTimeout);
            OutputStream os = socket.getOutputStream();
            os.write(request);
            os.flush();
            socket.shutdownOutput();

            InputStream is = socket.getInputStream();
            byte[] raw = readFully(is);
            ParsedHttpResponse parsed = parseHttpResponse(raw);

            long elapsed = System.currentTimeMillis() - start;
            int code = parsed.statusCode > 0
                    ? parsed.statusCode
                    : plugin.resolveStatusCode(parsed.body);
            boolean success = plugin.isSuccess(code);
            return new ForwardResult(code, parsed.body, parsed.headers, addr, elapsed, success);
        } catch (Exception e) {
            log.warn("HTTP 转发失败 target={}, timeoutMs={}", addr, timeoutMs, e);
            return new ForwardResult(503, null, null, addr, System.currentTimeMillis() - start, false);
        } finally {
            closeQuietly(socket);
        }
    }

    /** 构造完整 HTTP 请求：method/headers 透传，path 按 targetUrl 改写，body 用插件处理后的 payload。 */
    private byte[] buildHttpRequest(ForwardTarget target, ForwardRule rule,
                                    HttpRequest req, byte[] payload) {
        String method = (req == null || req.method.isEmpty()) ? "POST" : req.method;
        String uri = rewriteUri(rule, req);
        StringBuilder sb = new StringBuilder(256);
        sb.append(method).append(' ').append(uri).append(" HTTP/1.1\r\n");
        sb.append("Host: ").append(target.host).append(':').append(target.port).append("\r\n");
        if (req != null) {
            for (Map.Entry<String, String> e : req.headers.entrySet()) {
                String name = e.getKey();
                if (name == null || isHopByHop(name) || "host".equalsIgnoreCase(name)
                        || "content-length".equalsIgnoreCase(name)) {
                    continue;
                }
                sb.append(name).append(": ").append(e.getValue() == null ? "" : e.getValue()).append("\r\n");
            }
        }
        byte[] body = payload == null ? new byte[0] : payload;
        sb.append("Content-Length: ").append(body.length).append("\r\n");
        sb.append("Connection: close\r\n\r\n");

        byte[] head = sb.toString().getBytes(StandardCharsets.ISO_8859_1);
        byte[] out = new byte[head.length + body.length];
        System.arraycopy(head, 0, out, 0, head.length);
        System.arraycopy(body, 0, out, head.length, body.length);
        return out;
    }

    /** targetUrl 为路径前缀：把 receiveUrl 前缀替换为 targetUrl，query 原样保留。 */
    private String rewriteUri(ForwardRule rule, HttpRequest req) {
        String originalPath = req == null || req.path.isEmpty() ? "/" : req.path;
        String query = req == null ? "" : req.query;
        String target = rule == null ? null : trimToNull(rule.targetUrl);
        if (target == null) {
            return appendQuery(originalPath, query);
        }
        try {
            java.net.URI u = java.net.URI.create(target);
            String scheme = u.getScheme();
            if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                String p = u.getRawPath();
                target = (p == null || p.isEmpty()) ? "/" : p;
            }
        } catch (Exception e) {
            log.warn("targetUrl 不是合法 URL，按路径前缀处理: {}", target);
        }
        if (!target.startsWith("/")) target = "/" + target;

        String receive = trimToNull(rule.receiveUrl);
        String path;
        if (receive != null && originalPath.startsWith(receive)) {
            path = joinPath(target, originalPath.substring(receive.length()));
        } else {
            path = joinPath(target, originalPath);
        }
        return appendQuery(path, query);
    }

    private static String joinPath(String prefix, String rest) {
        if (rest == null || rest.isEmpty()) return prefix;
        if (prefix.endsWith("/") && rest.startsWith("/")) return prefix + rest.substring(1);
        if (!prefix.endsWith("/") && !rest.startsWith("/")) return prefix + "/" + rest;
        return prefix + rest;
    }

    private static String appendQuery(String path, String query) {
        return (query == null || query.isEmpty()) ? path : path + "?" + query;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean isHopByHop(String name) {
        return HOP_BY_HOP_HEADERS.contains(name.toLowerCase(Locale.ROOT));
    }

    /** 解析后端完整 HTTP 响应：status line / headers / body，兼容 chunked 编码。 */
    private static ParsedHttpResponse parseHttpResponse(byte[] raw) {
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (raw == null || raw.length == 0) return new ParsedHttpResponse(0, headers, new byte[0]);

        int headerEnd = -1;
        int sepLen = 0;
        for (int i = 0; i + 1 < raw.length; i++) {
            if (raw[i] == '\r' && raw[i + 1] == '\n' && i + 3 < raw.length
                    && raw[i + 2] == '\r' && raw[i + 3] == '\n') {
                headerEnd = i;
                sepLen = 4;
                break;
            }
            if (raw[i] == '\n' && raw[i + 1] == '\n') {
                headerEnd = i;
                sepLen = 2;
                break;
            }
        }
        if (headerEnd < 0) return new ParsedHttpResponse(0, headers, raw);

        String head = new String(raw, 0, headerEnd, StandardCharsets.ISO_8859_1);
        String[] lines = head.split("\\r?\\n");
        int status = 0;
        for (int i = 0; i < lines.length; i++) {
            if (i == 0) {
                String[] parts = lines[i].trim().split("\\s+", 3);
                if (parts.length >= 2) {
                    try {
                        status = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException ignored) {
                        // 非法状态行：降级给插件 resolveStatusCode 判定
                    }
                }
                continue;
            }
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                String name = lines[i].substring(0, colon).trim();
                if (!name.isEmpty()) headers.put(name, lines[i].substring(colon + 1).trim());
            }
        }

        int bodyStart = headerEnd + sepLen;
        byte[] body = bodyStart >= raw.length ? new byte[0]
                : Arrays.copyOfRange(raw, bodyStart, raw.length);
        String te = headers.get("transfer-encoding");
        if (te != null && te.toLowerCase(Locale.ROOT).contains("chunked")) {
            body = decodeChunked(body);
        } else {
            String cl = headers.get("content-length");
            if (cl != null) {
                try {
                    int len = Integer.parseInt(cl.trim());
                    if (len >= 0 && len < body.length) body = Arrays.copyOf(body, len);
                } catch (NumberFormatException ignored) {
                    // 非法 Content-Length：按实际读取到的字节处理
                }
            }
        }
        return new ParsedHttpResponse(status, headers, body);
    }

    private static byte[] decodeChunked(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int pos = 0;
        while (pos < data.length) {
            int lf = -1;
            for (int i = pos; i < data.length; i++) {
                if (data[i] == '\n') { lf = i; break; }
            }
            if (lf < 0) break;
            String sizeLine = new String(data, pos, lf - pos, StandardCharsets.ISO_8859_1).trim();
            int semi = sizeLine.indexOf(';');
            if (semi >= 0) sizeLine = sizeLine.substring(0, semi);
            int size;
            try {
                size = Integer.parseInt(sizeLine.trim(), 16);
            } catch (NumberFormatException e) {
                break;
            }
            pos = lf + 1;
            if (size == 0) break;
            if (pos + size > data.length) break;
            out.write(data, pos, size);
            pos += size;
            if (pos < data.length && data[pos] == '\r') pos++;
            if (pos < data.length && data[pos] == '\n') pos++;
        }
        return out.toByteArray();
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) return;
        try {
            socket.close();
        } catch (Exception e) {
            log.debug("关闭 socket 失败", e);
        }
    }

    private static final class ParsedHttpResponse {
        final int statusCode;
        final Map<String, String> headers;
        final byte[] body;

        ParsedHttpResponse(int statusCode, Map<String, String> headers, byte[] body) {
            this.statusCode = statusCode;
            this.headers = headers;
            this.body = body;
        }
    }

    private static final int MAX_RESPONSE_BYTES = 10 * 1024 * 1024;

    private byte[] readFully(InputStream is) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        int total = 0;
        while ((n = is.read(buf)) != -1) {
            total += n;
            if (total > MAX_RESPONSE_BYTES) {
                throw new java.io.IOException("response too large: exceeds " + MAX_RESPONSE_BYTES + " bytes");
            }
            bos.write(buf, 0, n);
        }
        byte[] r = bos.toByteArray();
        return r.length == 0 ? null : r;
    }

    // ============ 聚合（多目标）============

    private ForwardResult aggregate(ForwardStrategy strategy,
                                    List<CompletableFuture<ForwardResult>> futures,
                                    AtomicReferenceArray<ForwardResult> resultArr,
                                    AtomicIntegerArray arrivalSeq, int n, long timeoutMs) {
        try {
            switch (strategy) {
                case LAST_RESPONSE:
                    return lastArrived(futures, resultArr, arrivalSeq, n, timeoutMs);
                case FIRST_SUCCESS:
                    return firstMatch(futures, resultArr, arrivalSeq, n, timeoutMs, true);
                case FIRST_FAILURE:
                    return firstMatch(futures, resultArr, arrivalSeq, n, timeoutMs, false);
                case FIRST_RESPONSE:
                default:
                    return firstArrived(futures, resultArr, arrivalSeq, n, timeoutMs);
            }
        } catch (Exception e) {
            return fallback(resultArr, arrivalSeq, n, strategy != ForwardStrategy.FIRST_FAILURE);
        }
    }

    private ForwardResult firstArrived(List<CompletableFuture<ForwardResult>> futures,
                                       AtomicReferenceArray<ForwardResult> resultArr,
                                       AtomicIntegerArray arrivalSeq, int n, long timeoutMs) {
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
                                     AtomicIntegerArray arrivalSeq, int n, long timeoutMs, boolean wantSuccess) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        int bestIdx = -1;
        int bestSeq = Integer.MAX_VALUE;
        int seenCount = 0;
        while (seenCount < n) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) break;
            List<CompletableFuture<ForwardResult>> pending = new ArrayList<>(n - seenCount);
            for (int i = 0; i < n; i++) {
                if (arrivalSeq.get(i) < seenCount) pending.add(futures.get(i));
            }
            if (pending.isEmpty()) break;
            try {
                CompletableFuture.anyOf(pending.toArray(new CompletableFuture[0])).get(remaining, TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                break;
            }
            int arrived = 0;
            for (int i = 0; i < n; i++) {
                int seq = arrivalSeq.get(i);
                if (seq < 0) continue;
                arrived++;
                ForwardResult r = resultArr.get(i);
                if (r != null && r.success == wantSuccess && seq < bestSeq) {
                    bestSeq = seq;
                    bestIdx = i;
                }
            }
            seenCount = arrived;
            if (bestIdx >= 0) {
                cancelOthers(futures);
                return resultArr.get(bestIdx);
            }
        }
        return fallback(resultArr, arrivalSeq, n, wantSuccess);
    }

    private ForwardResult fallback(AtomicReferenceArray<ForwardResult> resultArr,
                                   AtomicIntegerArray arrivalSeq, int n, boolean wantSuccess) {
        ForwardResult earliestSuccess = null, earliestFail = null;
        int successSeq = Integer.MAX_VALUE, failSeq = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int seq = arrivalSeq.get(i);
            if (seq < 0) continue;
            ForwardResult r = resultArr.get(i);
            if (r == null) continue;
            if (r.success) {
                if (seq < successSeq) {
                    successSeq = seq;
                    earliestSuccess = r;
                }
            } else if (seq < failSeq) {
                failSeq = seq;
                earliestFail = r;
            }
        }
        if (wantSuccess) {
            return earliestSuccess != null ? earliestSuccess : (earliestFail != null ? earliestFail : nullResult());
        }
        return earliestFail != null ? earliestFail : (earliestSuccess != null ? earliestSuccess : nullResult());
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
