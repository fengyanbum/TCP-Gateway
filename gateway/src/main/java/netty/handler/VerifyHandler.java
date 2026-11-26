package netty.handler;

// netty/handler/VerifyHandler.java
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import model.CertificateContext;
import model.PortConfig;
import netty.PluginAttr;
import plugin.TcpPlugin;

public class VerifyHandler extends ChannelInboundHandlerAdapter {

    private final PortConfig config;

    public VerifyHandler(PortConfig config) {
        this.config = config;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        // 连接已断开，直接丢弃
        if (!ctx.channel().isActive()) {
            return;
        }

        // 不需要解密直接透传
        if (!config.needVerify) {
            ctx.fireChannelRead(msg);
            return;
        }

        // ✅ 从 Channel 中获取当前连接的插件（你要求的标准用法）
        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();
        if (plugin == null) {
            ctx.close();
            return;
        }

        // ===== 构建签名证书上下文（瘦身为编号引用，敏感信息不外露） =====
        CertificateContext certificateContext = new CertificateContext();
        certificateContext.certId = config.signCertId;
        certificateContext.certType = "SIGN";


        // 使用 plugin 验签
        boolean success = plugin.verify((byte[]) msg,certificateContext);
        if (!success) {
            ctx.close();
            return;
        }

        // 验签通过，交给下一个处理器
        ctx.fireChannelRead(msg);
    }
}
