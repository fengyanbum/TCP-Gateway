package core;

import model.CertificateInfo;

/**
 * 加密机 / 解密设备客户端（扩展点 = 设备线协议）。
 * <p>
 * 统一接口，实现按厂商多份（如 SansecEncryptionClient / WestoneEncryptionClient）。
 * vendor() 返回的厂商标识需与 gw_certificate_info.vendor 对应，
 * 由 CryptoDeviceClientFactory 据此路由。
 */
public interface EncryptionMachineClient {

    /** 厂商标识，与 gw_certificate_info.vendor 对应（大小写归一） */
    String vendor();

    /** 加密 */
    byte[] encrypt(CertificateInfo info, byte[] msg) throws Exception;

    /** 解密 */
    byte[] decrypt(CertificateInfo info, byte[] msg) throws Exception;
}
