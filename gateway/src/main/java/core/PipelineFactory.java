package core;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import model.PortConfig;
import plugin.PluginContext;

public class PipelineFactory {

    public static ChannelInitializer<SocketChannel> build(
            PortConfig config,
            PluginHolder holder,
            PluginContext ctx) {

        return new ServerChannelInitializer(config, holder, ctx);
    }
}
