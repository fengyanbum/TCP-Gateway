package netty;

// netty/TcpServer.java Netty Server

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;

public class TcpServer {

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
                .childHandler(initializer);

        channel = b.bind(port).sync().channel();
        System.out.println("端口启动: " + port);
    }

    public void stop() {
        boss.shutdownGracefully();
        worker.shutdownGracefully();
        if (channel != null) {
            channel.close();
        }
    }
}
