package netty.handler;

// netty/handler/RawFrameDecoder.java。无长度头场景下的整帧透传解码器。
// 当 lengthHeaderLength==0 时使用，将收到的每个 ByteBuf 原样向下传递，
// 与 ByteArrayEncoder 在 headerLength==0 时"不加长度头直接写出"的行为对称。

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;

import java.util.List;

public class RawFrameDecoder extends ByteToMessageDecoder {

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
        // 仅在有完整数据时整帧透传，避免拆包产生半包
        if (in.isReadable()) {
            out.add(in.readRetainedSlice(in.readableBytes()));
        }
    }
}
