package core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 设备客户端厂商路由工厂。
 * <p>
 * 各厂商实现在 Bootstrap 启动时 register；运行时按 gw_certificate_info.vendor
 * 归一化后查找对应实现，CryptoServiceImpl 不感知厂商差异。
 * <p>
 * 新增厂商 = 新增一个实现类 + 在 Bootstrap 注册一行，无需改动 CryptoService / 插件 / 管道。
 */
public class CryptoDeviceClientFactory {

    private final Map<String, SigningMachineClient> signers = new ConcurrentHashMap<>();
    private final Map<String, EncryptionMachineClient> ciphers = new ConcurrentHashMap<>();

    public void register(SigningMachineClient client) {
        if (client == null) throw new IllegalArgumentException("SigningMachineClient 不可为 null");
        signers.put(norm(client.vendor()), client);
    }

    public void register(EncryptionMachineClient client) {
        if (client == null) throw new IllegalArgumentException("EncryptionMachineClient 不可为 null");
        ciphers.put(norm(client.vendor()), client);
    }

    public SigningMachineClient signer(String vendor) {
        SigningMachineClient c = signers.get(norm(vendor));
        if (c == null) throw new IllegalStateException("无签名机厂商实现: " + vendor);
        return c;
    }

    public EncryptionMachineClient cipher(String vendor) {
        EncryptionMachineClient c = ciphers.get(norm(vendor));
        if (c == null) throw new IllegalStateException("无加密机厂商实现: " + vendor);
        return c;
    }

    /** 厂商名大小写 / 空白归一化，避免配置写法不一致导致路由失败 */
    private static String norm(String v) {
        return v == null ? "" : v.trim().toUpperCase();
    }
}
