package plugin;

/**
 * 网关注入给插件的能力上下文。
 * 由网关在插件加载 / 热更新时通过 TcpPlugin.init(this) 注入，
 * 插件保存引用后可在 handle() 中调用转发能力。
 */
public interface PluginContext {

    /**
     * 将 payload 转发到指定服务器组，按策略聚合，返回带状态码的结果。
     * 内部对所有节点并行扇出；传输层失败置 statusCode=503、body=null；
     * 传输成功时 statusCode 由 plugin.resolveStatusCode(body) 决定。
     *
     * @param groupName  服务器组名称（端口绑定的组，或全局定义的组）
     * @param payload    转发报文（通常为 handle() 处理后的字节）
     * @param strategy   聚合策略
     * @param timeoutMs  整体/单节点超时（毫秒），<=0 用组默认
     * @return 聚合结果；无任何响应时 body=null
     */
    ForwardResult forward(String groupName, byte[] payload, ForwardStrategy strategy, long timeoutMs);

    /**
     * 将 payload 转发到指定服务器组，使用端口级默认策略与超时
     * （PortConfig.forwardStrategy / PortConfig.forwardTimeoutMs，由网关在创建上下文时注入）。
     * 等价于 forward(groupName, payload, strategyFromConfig, timeoutFromConfig)。
     *
     * @param groupName 服务器组名称
     * @param payload   转发报文
     * @return 聚合结果；无任何响应时 body=null
     */
    ForwardResult forward(String groupName, byte[] payload);

    /**
     * 只读获取服务器组定义。不存在返回 null。
     */
    ServerGroup getGroup(String name);

    // ===== 托管加解密 / 加验签（按编号，网关自动读证书并调设备） =====
    // 插件在 handle() 内可调用，等价于"传入编号 → 程序自动读取证书 → 调用设备"。

    /** 按证书编号签名 */
    byte[] sign(long certId, byte[] msg) throws Exception;

    /** 按证书编号解密 */
    byte[] decrypt(long certId, byte[] msg) throws Exception;

    /** 按证书编号加密 */
    byte[] encrypt(long certId, byte[] msg) throws Exception;

    /** 按证书编号验签，返回是否通过 */
    boolean verify(long certId, byte[] msg) throws Exception;
}
