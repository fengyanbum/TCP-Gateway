package netty;

// netty/TcpServer.java Netty Server

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TcpServer {

    private static final Logger log = LoggerFactory.getLogger(TcpServer.class);

    private int port;
    private Channel channel;
    private EventLoopGroup boss;
    private EventLoopGroup worker;

    public TcpServer(int port) {
        this.port = port;
    }

    public void start(ChannelInitializer<?> initializer) throws Exception {

        boss = new NioEventLoopGroup(1);
        worker = new NioEventLoopGroup();

        ServerBootstrap b = new ServerBootstrap();
        b.group(boss, worker)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_REUSEADDR, true)
                .childHandler(initializer);

        channel = b.bind(port).sync().channel();
        log.info("端口启动: {}", port);
    }

    public void stop() {
        if (channel != null) {
            channel.close();
        }
        // ⭐ 等待优雅关闭完成，避免紧接着 /start 同端口时 BindException（TIME_WAIT）
        try {
            boss.shutdownGracefully().await(10, java.util.concurrent.TimeUnit.SECONDS);
            worker.shutdownGracefully().await(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Netty 事件循环关闭被中断, port={}", port, e);
        }
    }
}
