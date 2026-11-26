package plugin;

/**
 * 统一加解密 / 加验签服务接口（共享契约）。
 * <p>
 * 实现放在网关内部（core.CryptoServiceImpl），真正与签名机 / 加密机对话；
 * 插件默认方法（TcpPlugin）与 PluginContext 均经此接口托管加解密，
 * 开发者无需关心设备凭据与厂商差异。
 */
public interface CryptoService {

    /** 按证书编号签名 */
    byte[] sign(long certId, byte[] msg) throws Exception;

    /** 按证书编号解密 */
    byte[] decrypt(long certId, byte[] msg) throws Exception;

    /** 按证书编号加密 */
    byte[] encrypt(long certId, byte[] msg) throws Exception;

    /** 按证书编号验签，返回是否通过 */
    boolean verify(long certId, byte[] msg) throws Exception;
}
