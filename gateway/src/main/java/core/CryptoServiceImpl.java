package core;

import model.CertificateInfo;
import plugin.CryptoService;
import repository.CertificateInfoDao;

import java.util.Optional;

/**
 * 统一加解密 / 加验签服务实现（网关内部）。
 * <p>
 * 按证书编号查 gw_certificate_info，校验类型与启用状态，再按 vendor 路由到
 * 对应厂商设备客户端。查不到 / 禁用 / 类型不符 / 无厂商实现 均抛清晰异常（不静默透传）。
 */
public class CryptoServiceImpl implements CryptoService {

    private final CertificateInfoDao certDao;
    private final CryptoDeviceClientFactory factory;

    public CryptoServiceImpl(CertificateInfoDao certDao, CryptoDeviceClientFactory factory) {
        this.certDao = certDao;
        this.factory = factory;
    }

    @Override
    public byte[] sign(long certId, byte[] msg) throws Exception {
        CertificateInfo info = require(certId, "SIGN");
        return factory.signer(info.vendor).sign(info, msg);
    }

    @Override
    public boolean verify(long certId, byte[] msg) throws Exception {
        CertificateInfo info = require(certId, "SIGN");
        return factory.signer(info.vendor).verify(info, msg);
    }

    @Override
    public byte[] encrypt(long certId, byte[] msg) throws Exception {
        CertificateInfo info = require(certId, "ENCRYPT");
        return factory.cipher(info.vendor).encrypt(info, msg);
    }

    @Override
    public byte[] decrypt(long certId, byte[] msg) throws Exception {
        CertificateInfo info = require(certId, "ENCRYPT");
        return factory.cipher(info.vendor).decrypt(info, msg);
    }

    /** 取证书并校验启用状态与类型 */
    private CertificateInfo require(long certId, String expectedType) throws Exception {
        if (certId <= 0) {
            throw new IllegalArgumentException("证书编号无效: " + certId);
        }
        Optional<CertificateInfo> opt = certDao.findById(certId);
        if (!opt.isPresent()) {
            throw new IllegalStateException("证书不存在: certId=" + certId);
        }
        CertificateInfo info = opt.get();
        if (info.status != 1) {
            throw new IllegalStateException("证书已禁用: certId=" + certId + " name=" + info.certName);
        }
        if (!expectedType.equalsIgnoreCase(info.certType)) {
            throw new IllegalStateException(
                    "证书类型不符: certId=" + certId + " 期望=" + expectedType + " 实际=" + info.certType);
        }
        if (info.vendor == null || info.vendor.trim().isEmpty()) {
            throw new IllegalStateException("证书未配置厂商 vendor: certId=" + certId);
        }
        return info;
    }
}
