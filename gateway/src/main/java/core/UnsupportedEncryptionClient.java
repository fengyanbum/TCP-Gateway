package core;

import model.CertificateInfo;

/**
 * 占位实现：尚未对接加密机 / 解密设备线协议时使用。
 * <p>
 * 标准端口（未开启加解密）完全不受影响；开启加解密但厂商协议未接时，
 * 调用处抛清晰异常，便于定位，而非静默透传。
 */
public class UnsupportedEncryptionClient implements EncryptionMachineClient {

    @Override
    public String vendor() {
        return "UNSUPPORTED";
    }

    @Override
    public byte[] encrypt(CertificateInfo info, byte[] msg) throws Exception {
        throw new UnsupportedOperationException("加密机设备线协议未实现：vendor=" + info.vendor);
    }

    @Override
    public byte[] decrypt(CertificateInfo info, byte[] msg) throws Exception {
        throw new UnsupportedOperationException("解密设备线协议未实现：vendor=" + info.vendor);
    }
}
