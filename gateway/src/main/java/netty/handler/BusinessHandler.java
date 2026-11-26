package netty.handler;

// netty/handler/BusinessHandler.java  核心 Handler 示例
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import netty.PluginAttr;
import plugin.TcpPlugin;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BusinessHandler extends ChannelInboundHandlerAdapter {

    // ⭐ 业务线程池：handle() 可能阻塞（插件内 ctx.forward 做 socket IO），必须离开 Netty IO 线程
    private static final ExecutorService BIZ_POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "biz-handler");
        t.setDaemon(true);
        return t;
    });

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {

        if (!(msg instanceof byte[])) {
            ctx.close();
            return;
        }
        byte[] data = (byte[]) msg;

        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();

        // ⭐ 插件为空（连接建立时未绑定成功）直接关闭连接，避免 NPE
        if (plugin == null) {
            System.err.println("BusinessHandler: 插件为空，关闭连接 port=" + ctx.channel().localAddress());
            ctx.close();
            return;
        }

        // ⭐ offload 到业务线程池，避免阻塞 Netty IO 线程（v2 转发要求）
        BIZ_POOL.submit(() -> {
            try {
                byte[] result = plugin.handle(data);

                // ⭐ 插件返回 null 时跳过写出，避免 writeAndFlush(null) 异常
                if (result == null) {
                    System.err.println("BusinessHandler: 插件返回空响应，跳过 port=" + ctx.channel().localAddress());
                    return;
                }

                ctx.writeAndFlush(result);
            } catch (Exception e) {
                System.err.println("BusinessHandler: handle 异常 port=" + ctx.channel().localAddress());
                e.printStackTrace();
            }
        });
    }
}
