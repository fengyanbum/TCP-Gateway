package netty.handler;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import model.CertificateContext;
import model.PortConfig;
import netty.PluginAttr;
import plugin.TcpPlugin;

//加密处理器（出站）
public class EncryptHandler extends ChannelOutboundHandlerAdapter {

    private final PortConfig config;

    public EncryptHandler(PortConfig config) {
        this.config = config;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (!ctx.channel().isActive()) {
            return;
        }

        // 不需要解密直接透传
        if (!config.needEncrypt) {
            ctx.write(msg, promise);
            return;
        }

        // ⭐ 从连接中获取插件（连接级隔离）
        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();
        if (plugin == null) {
            System.err.println("插件不存在: port=" + config.port);
            ctx.close();
            return;
        }

        // ===================== 加密 =====================

        // ===== 构建加密证书上下文 =====
        CertificateContext certificateContext = new CertificateContext();
        certificateContext.serverURL = config.encryptServerURL;
        certificateContext.userName = config.encryptServerUserName;
        certificateContext.password = config.encryptServerPassword;
        certificateContext.certDN = config.encryptCertDN;
        certificateContext.certSN = config.encryptCertSN;
        byte[] encrypted= plugin.encrypt((byte[]) msg, certificateContext);
        ctx.write(encrypted, promise);
    }

}
