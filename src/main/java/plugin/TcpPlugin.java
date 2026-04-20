package plugin;

import model.CertificateContext;

// plugin/TcpPlugin.java 插件开发需定义接口
public interface TcpPlugin {

    /**
     * 业务处理（必须实现）
     */
    byte[] handle(byte[] msg) throws Exception;

    /**
     * 验签（可选）
     *
     * @return
     */
    default boolean verify(byte[] msg, CertificateContext ctx) throws Exception {
        // 默认不做处理
        return true;
    }

    /**
     * 签名（可选）
     */
    default byte[] sign(byte[] msg, CertificateContext ctx) throws Exception {
        return msg;
    }

    /**
     * 解密（可选）
     */
    default byte[] decrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return msg;
    }

    /**
     * 加密（可选）
     */
    default byte[] encrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return msg;
    }
}