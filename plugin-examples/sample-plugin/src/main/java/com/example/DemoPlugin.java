package com.example;

import plugin.TcpPlugin;
import plugin.PluginContext;
import plugin.ForwardResult;
import plugin.ForwardStrategy;
import plugin.ServerGroup;

/**
 * 示例插件：演示如何基于 gateway 的 plugin-api（com.baiym:plugin-api）开发插件。
 *
 * 编译期只需 provided 依赖 plugin-api；运行时由网关通过 URLClassLoader 父加载器
 * 提供同一份 plugin.TcpPlugin，从而 instanceof 可通过、热更新生效。
 *
 * 构建产物（fat-jar）不得包含 plugin/* 类（铁律），否则会出现两份 TcpPlugin。
 */
public class DemoPlugin implements TcpPlugin {

    private transient PluginContext ctx;

    /** 网关注入转发 / 服务器组上下文 */
    @Override
    public void init(PluginContext ctx) {
        this.ctx = ctx;
        ServerGroup g = ctx.getGroup("default");
        System.out.println("[DemoPlugin] init, default group = " + (g == null ? "null" : g.name));
    }

    /**
     * 业务处理：
     *  - 心跳类报文 → 固定格式直接返回（不转发）
     *  - 其余报文   → 转发到端口绑定的服务器组，取第一个成功响应
     */
    @Override
    public byte[] handle(byte[] msg) throws Exception {
        if (msg == null) return new byte[0];

        String text = new String(msg, java.nio.charset.StandardCharsets.UTF_8).trim();

        // 固定格式返回分支
        if ("PING".equals(text)) {
            return "PONG".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }

        // 下发分支：转发到服务器组，取第一个成功响应（策略 / 超时可省略用端口默认）
        ForwardResult r = ctx.forward("default", msg, ForwardStrategy.FIRST_SUCCESS, 3000);
        if (r != null && r.body != null) {
            return r.body;
        }
        // 无响应 → 返回空，网关按 503 处理
        return new byte[0];
    }

    // 个性化加解密示例（可选）：不覆写即走网关托管 CryptoService（按 certId 自动调设备）。
    // 如需私有算法，整方法覆写即可，参数 CertificateContext 仅含编号，无 password：
    //
    // @Override
    // public byte[] sign(byte[] m, model.CertificateContext c) throws Exception {
    //     return m; // 自定义签名逻辑
    // }
}
