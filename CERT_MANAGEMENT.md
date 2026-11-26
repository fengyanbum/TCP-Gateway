# 证书统一管理设计（CERT_MANAGEMENT）

> 状态：设计已定稿（2026-07-22），**核心代码已实现并编译通过**（2026-07-22）。
> 目标：统一接管所有加解密 / 加验签，凭据不外露给插件，开发者只继承通用方法或按需覆写。

---

## 1. 设计原则

1. **统一管理**：证书与设备连接集中存于 `certificate_info`，端口仅引用编号（id），不再内联任何设备参数。
2. **API 提供统一加密接口**：`TcpPlugin.sign / decrypt / encrypt / verify` 作为插件面向的统一入口，默认值由网关实现——插件"什么都不写"即获得托管加解密。
3. **实现放在应用内**：网关内置 `CryptoService` + 设备客户端，真正与签名机 / 加密机对话。
4. **继承即用 / 个性化可覆写**：
   - 标准插件：不覆写即继承默认实现（托管加解密）。
   - 个性化插件：在 `sign / decrypt / encrypt / verify` 自行实现（仍只拿到编号，无 password）。
5. **安全边界**：插件全程不接触 `password / serverURL`；`CertificateContext` 退化为"编号引用" DTO，敏感信息只在网关内部流动。

---

## 2. 分层与职责

| 层 | 模块 | 内容 |
|----|------|------|
| 共享 API（plugin-api，零外部依赖） | `TcpPlugin`（扩展默认方法）、`PluginContext`（扩展）、`CertificateContext`（瘦身）、`CryptoService`（接口）、`CryptoServiceRegistry`（持有器） | 插件编译期可见的契约 |
| 网关实现（core） | `CryptoServiceImpl`、`SigningMachineClient`、`EncryptionMachineClient`（占位）、`Bootstrap` 注册 | 真正落地的实现与设备对接 |

> 注：`CryptoService` 接口与 `CryptoServiceRegistry` 必须放在共享包，否则插件无法编译其默认方法。网关在 `Bootstrap` 启动时 `setInstance`；因 plugin 通过 parent classloader 共享网关类，默认方法运行时取到的就是网关注册的同一实例（与现有 `TcpPlugin` 共享机制一致）。

---

## 3. 证书模型（不变，即"设备连接"）

`certificate_info` 一条记录 = 一台设备（签名机 / 加密机）的连接配置：

- `cert_type ∈ {SIGN, ENCRYPT}`：区分签名机 / 加密机。
- **`vendor`（新增）**：厂商名称，例如 `SANSEC` / `WESTONE` / `INFOSEC` 等。运行时按此值路由到对应厂商的设备客户端实现（见 §6.5）。
- `server_url / username / password / cert_dn / cert_sn / ext_data`：访问该设备的凭据与定位信息。`ext_data`（JSON）承载各厂商私有参数（如端口、appId、算法套件），不进主字段。
- `status`：启用 / 禁用。
- `id`：编号（插件统一用数字 id 引用）。

> **多厂商核心**：接口统一（`SigningMachineClient` / `EncryptionMachineClient`），实现按 `vendor` 多份。配置证书时一并选定厂商，网关据此挑选实现，同一套 `CryptoService` 调用逻辑不感知厂商差异。

---

## 4. 端口配置（port_config）变更

**删除 10 个内联字段**（当前由 handler 直接 build 成 `CertificateContext` 透传给插件，正是要消除的泄露点）：

```
sign_server_url / sign_server_username / sign_server_password / sign_cert_dn / sign_cert_sn
encrypt_server_url / encrypt_server_username / encrypt_server_password / encrypt_cert_dn / encrypt_cert_sn
```

**新增 2 个引用字段**：

```
sign_cert_id    BIGINT   -- 可空，引用 certificate_info.id（签名机 / 验签所用）
encrypt_cert_id BIGINT   -- 可空，引用 certificate_info.id（加密机 / 解密所用）
```

`need_sign / need_verify / need_encrypt / need_decrypt` 保留为开关不变。

> 迁移脚本见 §8。读取路径 `JdbcUtil.ListQueryByDataBean` 已 snakeToCamel；写入路径必须在 DAO `colMap` 用 snake_case（项目已知坑，forward 字段已示范）。

---

## 5. API 契约

### 5.1 TcpPlugin（管道级统一入口，默认实现由网关提供）

```java
// 默认实现 = 网关托管的 CryptoService；插件可整方法覆写做个性化
default byte[]   sign(byte[] msg, CertificateContext ctx)    throws Exception { return CryptoServiceRegistry.getInstance().sign(ctx.certId, msg); }
default byte[]   decrypt(byte[] msg, CertificateContext ctx) throws Exception { return CryptoServiceRegistry.getInstance().decrypt(ctx.certId, msg); }
default byte[]   encrypt(byte[] msg, CertificateContext ctx) throws Exception { return CryptoServiceRegistry.getInstance().encrypt(ctx.certId, msg); }
default boolean  verify(byte[] msg, CertificateContext ctx)    throws Exception { return CryptoServiceRegistry.getInstance().verify(ctx.certId, msg); }
```

- **标准插件**：不写任何加解密代码，继承即用。
- **个性化插件**：覆写上述方法自行实现（参数 `ctx` 只含 `certId`，无 password）。

### 5.2 PluginContext（handle 内按编号调托管加解密）

```java
byte[]   sign(long certId, byte[] msg)    throws Exception;
byte[]   decrypt(long certId, byte[] msg) throws Exception;
byte[]   encrypt(long certId, byte[] msg) throws Exception;
boolean  verify(long certId, byte[] msg)   throws Exception;
```

插件在 `handle()` 内 `ctx.sign(certId, msg)` 即可把报文送到对应设备完成动作——对应你要求的"传入编号 → 程序自动读取证书 → 调用设备"。

### 5.3 CertificateContext（瘦身为引用 DTO）

```java
public class CertificateContext {
    public long   certId;     // 唯一引用，取代原 serverURL/password 等
    public String certType;   // SIGN / ENCRYPT（可选，便于调试）
    public String certName;   // 可选，便于调试
}
```

**破坏性变更**：移除 `serverURL / userName / password / certDN / certSN / ext` 字段。当前无外部插件，需同步插件作者；网关内部 handler 不再向插件暴露任何敏感字段。

---

## 6. 网关实现

### 6.1 CryptoService（接口，共享包）

```java
public interface CryptoService {
    byte[]  sign(long certId, byte[] msg)    throws Exception;
    byte[]  decrypt(long certId, byte[] msg) throws Exception;
    byte[]  encrypt(long certId, byte[] msg) throws Exception;
    boolean verify(long certId, byte[] msg)   throws Exception;
}
```

### 6.2 CryptoServiceImpl（core，实现）

- 持有 `CertificateInfoDao` + `CryptoDeviceClientFactory`（厂商路由，见 §6.5）。
- `sign / verify` → 按 `certId` 查 `CertificateInfo`（校验 `cert_type = SIGN`、`status` 启用）→ 用 `info.vendor` 从工厂取 `SigningMachineClient` → 调用。
- `encrypt / decrypt` → `cert_type = ENCRYPT` → 用 `info.vendor` 取 `EncryptionMachineClient` → 调用。
- 设备连接参数（`server_url / username / password / cert_dn / cert_sn / ext_data`）整个 `CertificateInfo` 传给设备客户端，厂商实现自行解析所需字段。
- 查不到 / 禁用 / 类型不符 / 无对应厂商实现 → 抛清晰异常（不静默透传）。

### 6.3 CryptoDeviceClient（扩展点 = 设备线协议，按厂商多实现）

统一接口不变，实现按厂商各写一份：

```java
public interface SigningMachineClient {
    String vendor();  // 厂商标识，与 certificate_info.vendor 对应
    byte[]  sign(CertificateInfo info, byte[] msg)   throws Exception;
    boolean verify(CertificateInfo info, byte[] msg) throws Exception;
}
public interface EncryptionMachineClient {
    String vendor();
    byte[] encrypt(CertificateInfo info, byte[] msg) throws Exception;
    byte[] decrypt(CertificateInfo info, byte[] msg) throws Exception;
}
```

- **设备线协议 = 待对接扩展点**（厂商 SDK / HTTP / socket）。每个厂商一个实现类，如 `SansecSigningClient`、`WestoneSigningClient`。
- 未对接前提供占位实现（如 `UnsupportedSigningClient`），`sign/verify` 抛 `UnsupportedOperationException("厂商[X]设备线协议未实现")` 并打日志。
- 占位阶段：标准端口（未开启加解密）完全不受影响；开启加解密但厂商协议未接时，调用处抛清晰异常，便于定位。

### 6.4 CryptoDeviceClientFactory（厂商路由）

```java
public class CryptoDeviceClientFactory {
    private final Map<String, SigningMachineClient>    signers  = new ConcurrentHashMap<>();
    private final Map<String, EncryptionMachineClient> ciphers  = new ConcurrentHashMap<>();

    public void register(SigningMachineClient c)    { signers.put(norm(c.vendor()), c); }
    public void register(EncryptionMachineClient c) { ciphers.put(norm(c.vendor()), c); }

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
    private static String norm(String v) { return v == null ? "" : v.trim().toUpperCase(); }
}
```

- 厂商名大小写/空白归一化，避免配置写法不一致导致路由失败。
- 新增厂商 = 新增一个实现类 + 在 `Bootstrap` 注册，无需改动 `CryptoService` / 插件 / 管道。

### 6.5 注册

- `Bootstrap` 启动：
  1. 构造 `CryptoDeviceClientFactory`，`register(...)` 所有已实现厂商客户端（含占位）。
  2. 构造 `CryptoServiceImpl(certificateInfoDao, factory)`。
  3. `CryptoServiceRegistry.setInstance(cryptoServiceImpl)`。
- `TcpPlugin` 默认方法经 `CryptoServiceRegistry.getInstance()` 调用。
- 后续可升级为 Java SPI（`ServiceLoader`）自动发现厂商实现，进一步解耦（可选）。

---

## 7. 处理链路（与现有管道一致）

- **入站**：`VerifyHandler` / `DecryptHandler` 由 `need_verify / need_decrypt` 控制；开启时 build 瘦身 `CertificateContext(certId, type)` → `plugin.verify / decrypt(msg, ctx)`（默认 → `CryptoService`）。
- **出站**：`SignHandler` / `EncryptHandler` 同理，开启时 → `plugin.sign / encrypt`（默认 → `CryptoService`）。
- **handle() 内**：插件可 `ctx.sign / decrypt / encrypt / verify(certId, msg)` 调托管加解密。
- 管道顺序、连接级隔离（plugin 从 `PluginAttr.KEY` 取）均保持不变。

---

## 8. DB 迁移

**SQLite**

```sql
-- certificate_info 新增厂商列
ALTER TABLE certificate_info ADD COLUMN vendor TEXT;

-- port_config 新增引用列
ALTER TABLE port_config ADD COLUMN sign_cert_id    INTEGER;
ALTER TABLE port_config ADD COLUMN encrypt_cert_id INTEGER;

-- 删除内联设备字段（确认无生产数据后执行）
ALTER TABLE port_config DROP COLUMN sign_server_url;
ALTER TABLE port_config DROP COLUMN sign_server_username;
ALTER TABLE port_config DROP COLUMN sign_server_password;
ALTER TABLE port_config DROP COLUMN sign_cert_dn;
ALTER TABLE port_config DROP COLUMN sign_cert_sn;
ALTER TABLE port_config DROP COLUMN encrypt_server_url;
ALTER TABLE port_config DROP COLUMN encrypt_server_username;
ALTER TABLE port_config DROP COLUMN encrypt_server_password;
ALTER TABLE port_config DROP COLUMN encrypt_cert_dn;
ALTER TABLE port_config DROP COLUMN encrypt_cert_sn;
```

**Oracle**

```sql
ALTER TABLE certificate_info ADD (vendor VARCHAR2(64));
ALTER TABLE port_config ADD (sign_cert_id NUMBER(19), encrypt_cert_id NUMBER(19));
ALTER TABLE port_config DROP (sign_server_url, sign_server_username, sign_server_password, sign_cert_dn, sign_cert_sn,
                               encrypt_server_url, encrypt_server_username, encrypt_server_password, encrypt_cert_dn, encrypt_cert_sn);
```

> 注意：SQLite `DROP COLUMN` 需 3.35+；旧数据若需保留，先将其内联字段转为 `certificate_info` 记录并回填 `sign_cert_id / encrypt_cert_id`（一次性脚本）。

---

## 9. 安全收益

- 插件只持 `certId`，**绝不见 password / serverURL**。
- 设备凭据集中在网关 + DB，便于轮换、审计、统一管控。
- `CertificateContext` 不再携带任何敏感字段。

---

## 10. 实现清单（已落代码）

- [x] `CertificateContext` 瘦身（移除敏感字段，加 `certId / certType / certName`）
- [x] `CertificateInfo` 模型新增 `vendor` 字段
- [x] 共享包新增 `CryptoService` 接口 + `CryptoServiceRegistry` 持有器
- [x] `TcpPlugin` 默认方法改为委托 `CryptoService`
- [x] `PluginContext` / `PluginContextImpl` 新增 4 个按编号调托管加解密的方法
- [x] core 新增 `CryptoServiceImpl`（注入 `CertificateInfoDao` + `CryptoDeviceClientFactory`，按 `cert_type` 校验、按 `vendor` 路由）
- [x] core 新增 `SigningMachineClient` / `EncryptionMachineClient` 接口（含 `vendor()`）
- [x] core 新增 `CryptoDeviceClientFactory`（按 vendor 注册/查找，大小写归一）
- [x] core 新增占位厂商实现（`UnsupportedSigningClient` / `UnsupportedEncryptionClient`，抛清晰异常）
- [x] `PortConfig` 模型：删 10 字段，加 `signCertId / encryptCertId`
- [x] `PortConfigDaoImpl` colMap 同步（snake_case）
- [x] `CertificateInfoDaoImpl` colMap 增加 `vendor`
- [x] `init_sqlite.sql` / `init_oracle.sql` 同步 schema（certificate_info.vendor + port_config 引用列）
- [x] 四个 Handler：由新 cert id 字段 build 瘦身 `CertificateContext`
- [x] `Bootstrap` 构造 `CryptoDeviceClientFactory` → 注册厂商实现 → 构造并注册 `CryptoService`
- [x] `PLUGIN_GUIDE.md` 增补"证书托管用法"章节
- [ ] 设备线协议对接（外部依赖 / 厂商 SDK，独立任务）— 占位实现已可编译可跑，接好任一厂商替换占位类即可

---

## 11. 兼容性提醒

- `CertificateContext` 字段变更是**破坏性**的；当前无外部插件，可在落地时一并改。
- 占位设备客户端未实现时，启用加解密会抛清晰异常（非静默透传），便于联调。
- 旧端口数据中内联字段需迁移为 `certificate_info` 记录（人工或脚本）。
