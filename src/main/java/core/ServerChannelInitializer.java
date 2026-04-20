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
import netty.handler.SignHandler;
import netty.handler.VerifyHandler;
import plugin.TcpPlugin;

public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final PortConfig config;
    private final PluginHolder holder;

    public ServerChannelInitializer(PortConfig config, PluginHolder holder) {
        this.config = config;
        this.holder = holder;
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
        ch.pipeline()
                .addLast(new FrameDecoder(this.config.lengthHeaderLength)) // 解析包头
                .addLast(new io.netty.handler.codec.bytes.ByteArrayDecoder()) // 解析包体
                .addLast(new VerifyHandler(this.config)) // 验签
                .addLast(new DecryptHandler(this.config)) // 解密
                .addLast(new BusinessHandler()) // 业务处理
                .addLast(new EncryptHandler(this.config)) // 加密
                .addLast(new SignHandler(this.config)) // 签名
                .addLast(new ByteArrayEncoder(this.config.lengthHeaderLength)); // 编码
    }
}
