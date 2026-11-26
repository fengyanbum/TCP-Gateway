package netty.handler;

// netty/handler/SignHandler.java

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import model.CertificateContext;
import model.PortConfig;
import netty.PluginAttr;
import plugin.TcpPlugin;

public class SignHandler extends ChannelOutboundHandlerAdapter {

    private final PortConfig config;

    public SignHandler(PortConfig config) {
        this.config = config;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        // 连接已断开，不发送
        if (!ctx.channel().isActive()) {
            return;
        }


        // 不需要解密直接透传
        if (!config.needSign) {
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

        // ===== 构建签名证书上下文（瘦身为编号引用，敏感信息不外露） =====
        CertificateContext certificateContext = new CertificateContext();
        certificateContext.certId = config.signCertId;
        certificateContext.certType = "SIGN";

        // ===================== 发送前签名 =====================
        // ⭐ 统一接口调用（不再 instanceof）
        byte[] signedData = plugin.sign((byte[]) msg, certificateContext);

        // 发送签名后的数据
        ctx.write(signedData, promise);
    }
}
