package core;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import model.PortConfig;

public class PipelineFactory {

    public static ChannelInitializer<SocketChannel> build(
            PortConfig config,
            PluginHolder holder) {

        return new ServerChannelInitializer(config, holder);
    }
}
