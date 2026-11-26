package model;

import Util.DefaultParam;

// model/PortConfig.java 配置模型
public class PortConfig {
    public long id;
    public int port;
    public String jarPath;
    public String className;

    // 协议配置：0无长度头，2两字节长度头，4四字节长度头
    public int lengthHeaderLength = DefaultParam.PROTOCOL_DEFAULT.LENGTH_HEADER_LENGTH;

    public boolean needDecrypt = DefaultParam.PROTOCOL_DEFAULT.NEED_DECRYPT;
    public boolean needEncrypt = DefaultParam.PROTOCOL_DEFAULT.NEED_ENCRYPT;
    public boolean needVerify = DefaultParam.PROTOCOL_DEFAULT.NEED_VERIFY;
    public boolean needSign = DefaultParam.PROTOCOL_DEFAULT.NEED_SIGN;

    // 证书引用（取代原 10 个内联设备字段）：指向 certificate_info.id
    public long signCertId;     // 签名机 / 验签所用（cert_type=SIGN）
    public long encryptCertId;  // 加密机 / 解密所用（cert_type=ENCRYPT）

    public int status = DefaultParam.STATUS.ACTIVE;
    public long createTime;
    public long updateTime;

    // ===== 转发（v2）=====
    /** 本端口绑定的服务器组名称；为空=不转发 */
    public String serverGroupName;
    /** 默认聚合策略：1=FIRST_RESPONSE 2=LAST_RESPONSE 3=FIRST_SUCCESS 4=FIRST_FAILURE */
    public int forwardStrategy = 1;
    /** 默认每节点连接+读取超时（毫秒） */
    public int forwardTimeoutMs = 3000;
}
