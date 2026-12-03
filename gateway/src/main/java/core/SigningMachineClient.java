package core;

import model.CertificateInfo;

/**
 * 签名机 / 验签设备客户端（扩展点 = 设备线协议）。
 * <p>
 * 统一接口，实现按厂商多份（如 SansecSigningClient / WestoneSigningClient）。
 * vendor() 返回的厂商标识需与 gw_certificate_info.vendor 对应，
 * 由 CryptoDeviceClientFactory 据此路由。
 */
public interface SigningMachineClient {

    /** 厂商标识，与 gw_certificate_info.vendor 对应（大小写归一） */
    String vendor();

    /** 签名 */
    byte[] sign(CertificateInfo info, byte[] msg) throws Exception;

    /** 验签，返回是否通过 */
    boolean verify(CertificateInfo info, byte[] msg) throws Exception;
}
