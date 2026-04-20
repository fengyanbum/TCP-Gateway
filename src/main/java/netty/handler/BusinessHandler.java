package netty.handler;

// netty/handler/BusinessHandler.java  核心 Handler 示例
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import netty.PluginAttr;
import plugin.TcpPlugin;

public class BusinessHandler extends ChannelInboundHandlerAdapter {

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {

        byte[] data = (byte[]) msg;

        TcpPlugin plugin = ctx.channel().attr(PluginAttr.KEY).get();

        byte[] result = plugin.handle(data);

        ctx.writeAndFlush(result);
    }
}
