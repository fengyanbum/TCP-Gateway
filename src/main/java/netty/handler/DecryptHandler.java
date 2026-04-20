// netty/handler/DecryptHandler.java
package netty.handler;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import model.CertificateContext;
import model.PortConfig;
import netty.PluginAttr;
import plugin.TcpPlugin;

//解密处理器（入站）
public class DecryptHandler extends ChannelInboundHandlerAdapter {

    private final PortConfig config;

    public DecryptHandler(PortConfig config) {
        this.config = config;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {


        // 不需要解密直接透传
        if (!config.needDecrypt) {
            super.channelRead(ctx, msg);
            return;
        }

        // ⭐ 从连接中获取插件（连接级隔离）
        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();

        if (plugin == null) {
            System.err.println("插件不存在: port=" + config.port);
            ctx.close();
            return;
        }

        // ===== 构建加密证书上下文 =====
        CertificateContext certificateContext = new CertificateContext();
        certificateContext.serverURL = config.encryptServerURL;
        certificateContext.userName = config.encryptServerUserName;
        certificateContext.password = config.encryptServerPassword;
        certificateContext.certDN = config.encryptCertDN;
        certificateContext.certSN = config.encryptCertSN;

        byte[] result;

        try {
            // ⭐ 统一接口调用（不再 instanceof）
            result = plugin.decrypt((byte[]) msg, certificateContext);

            if (result == null) {
                throw new RuntimeException("解密返回为空");
            }

        } catch (Exception e) {

            System.err.println("解密失败: port=" + config.port);
            e.printStackTrace();

            ctx.close();
            return;
        }

        // ===== 继续往下传 =====
        super.channelRead(ctx, result);
    }
}
