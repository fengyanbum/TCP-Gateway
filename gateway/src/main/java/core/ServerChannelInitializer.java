package core;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import model.PortConfig;
import netty.PluginAttr;
import netty.handler.BusinessHandler;
import netty.handler.ByteArrayEncoder;
import netty.handler.DecryptHandler;
import netty.handler.EncryptHandler;
import netty.handler.FrameDecoder;
import netty.handler.RawFrameDecoder;
import netty.handler.SignHandler;
import netty.handler.VerifyHandler;
import plugin.PluginContext;
import plugin.TcpPlugin;

public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final PortConfig config;
    private final PluginHolder holder;
    private final PluginContext ctx;

    public ServerChannelInitializer(PortConfig config, PluginHolder holder, PluginContext ctx) {
        this.config = config;
        this.holder = holder;
        this.ctx = ctx;
    }

    /**
     * 定义处理流程
     *
     * @param ch
     */
    @Override
    protected void initChannel(SocketChannel ch) {
        // ⭐ 关键：连接建立时绑定插件（连接级隔离）
        TcpPlugin plugin = holder.get();
        ch.attr(PluginAttr.KEY).set(plugin);
        // ⭐ v2：注入转发上下文到连接属性，便于需要时从 channel 直接取用
        ch.attr(PluginAttr.KEY_CTX).set(ctx);
        int headerLength = this.config.lengthHeaderLength;
        // ⭐ 出站 handler 必须排在入站 BusinessHandler 之前（更靠近 head），
        // 否则 ctx.write() 反向传播时无法命中 Encrypt/Sign/ByteArrayEncoder。
        ch.pipeline()
                .addLast(new ByteArrayEncoder(headerLength)) // 编码（出站，靠 head）
                .addLast(new SignHandler(this.config)) // 签名（出站）
                .addLast(new EncryptHandler(this.config)) // 加密（出站）
                .addLast(headerLength == 0
                        ? new RawFrameDecoder() // 无长度头：整帧透传
                        : new FrameDecoder(headerLength)) // 解析包头（入站）
                .addLast(new io.netty.handler.codec.bytes.ByteArrayDecoder()) // 解析包体
                .addLast(new VerifyHandler(this.config)) // 验签
                .addLast(new DecryptHandler(this.config)) // 解密
                .addLast(new BusinessHandler()); // 业务处理（入站，靠 tail）
    }
}
