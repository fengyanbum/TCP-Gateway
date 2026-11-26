package netty.handler;

// netty/handler/FrameDecoder.java。报文粘包拆包

import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import Util.DefaultParam;

// 动态长度解码器
public class FrameDecoder extends LengthFieldBasedFrameDecoder {

    public FrameDecoder(int headerLength) {
        super(DefaultParam.NETTY.MAX_FRAME_LENGTH,
                DefaultParam.NETTY.LENGTH_FIELD_OFFSET,
                checkHeaderLength(headerLength),
                DefaultParam.NETTY.LENGTH_FIELD_ADJUSTMENT,
                headerLength
        );
    }

    // super() 必须是构造器首条语句（JDK 11），故将校验放入静态方法在参数位置执行
    private static int checkHeaderLength(int headerLength) {
        if (headerLength != 1 && headerLength != 2 && headerLength != 3
                && headerLength != 4 && headerLength != 8) {
            throw new IllegalArgumentException(
                    "lengthHeaderLength 必须为 1/2/3/4/8，当前值=" + headerLength
                            + "（0 表示无长度头，请使用 RawFrameDecoder）");
        }
        return headerLength;
    }
}
