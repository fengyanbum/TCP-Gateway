package netty.handler;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;

public class ByteArrayEncoder extends ChannelOutboundHandlerAdapter {

    private final int headerLength;

    public ByteArrayEncoder(int headerLength) {
        this.headerLength = headerLength;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {

        byte[] data = (byte[]) msg;

        ByteBuf buf = ctx.alloc().buffer(this.headerLength + data.length);
        if (this.headerLength == 2) {
            buf.writeShort(data.length);    // 2字节 short
        } else if (this.headerLength == 4) {
            buf.writeInt(data.length);      // 4字节 int
        }
        buf.writeBytes(data);

        super.write(ctx, buf, promise);
    }
}
