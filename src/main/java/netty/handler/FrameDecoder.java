package netty.handler;

// netty/handler/FrameDecoder.java。报文粘包拆包

import io.netty.handler.codec.LengthFieldBasedFrameDecoder;

// 动态长度解码器
public class FrameDecoder extends LengthFieldBasedFrameDecoder {

    public FrameDecoder(int headerLength) {
        super(1024 * 1024 * 10, // 最大报文长度 10MB（可调）
                0, // 长度字段偏移（从第0字节开始）
                headerLength, // 长度字段长度（4字节）
                0, // 长度补偿
                headerLength // 跳过长度字段
        );
    }
}
