# 证书统一管理设计（CERT_MANAGEMENT）

> 状态：证书托管机制已实现（2026-12-03）。
>
> 当前架构：证书引用绑定在**转发规则**（`gw_forward_rule`）上，由网关解析为 certId 注入 `ForwardRule`；
> pipeline 中没有 Sign/Verify/Encrypt/Decrypt handler，也没有 `need_*` 开关。
> 加解密/加验签由插件在 `handle()` 内按 `rule.signMode` / `rule.encryptMode` 主动调用 `ctx.sign/encrypt/decrypt/verify`。

## 1. 设计原则

1. **统一管理**：证书与设备连接集中存于 `gw_certificate_info`，转发规则按名称引用证书，不内联任何设备参数，端口不持有证书引用。
2. **API 提供统一加密接口**：`TcpPlugin` 的默认方法与 `PluginContext` 的按编号方法都由网关托管的 `CryptoService` 实现。
3. **实现放在应用内**：网关内置 `CryptoServiceImpl` + 设备客户端，真正与签名机 / 加密机对话。
4. **继承即用 / 个性化可覆写**：标准插件不覆写即获得托管加解密；个性化插件可整方法覆写，参数只含编号，无 password。
5. **安全边界**：插件全程不接触 `password / serverUrl`；`CertificateContext` 退化为“编号引用” DTO，敏感信息只在网关内部流动。

## 2. 分层与职责

| 层 | 模块 | 内容 |
|----|------|------|
| 共享 API（plugin-api，零外部依赖） | `TcpPlugin`、`PluginContext`、`CertificateContext`、`CryptoService`、`CryptoServiceRegistry` | 插件编译期可见的契约 |
| 网关实现（core / app） | `CryptoServiceImpl`、`CryptoDeviceClientFactory`、`SigningMachineClient` / `EncryptionMachineClient`（接口）、`Unsupported*Client`（占位）、`AppConfig.cryptoService()` 注册 | 真正落地的实现与设备对接 |

> `CryptoService` 与 `CryptoServiceRegistry` 放在 `plugin-api`，插件默认方法通过 `CryptoServiceRegistry.getInstance()` 取到网关在 `AppConfig` 启动时注册的实例。

## 3. 证书模型（`gw_certificate_info`）

一条记录 = 一台设备（签名机 / 加密机）的连接配置：

- `cert_type`：区分签名机 / 加密机（约定 `SIGN` / `ENCRYPT`）。
- `vendor`：厂商名称（如 `SANSEC` / `WESTONE` / `INFOSEC`），运行时按此值路由到对应厂商设备客户端。
- `server_url / username / password / cert_dn / cert_sn / ext_data`：访问设备的凭据与定位信息；`ext_data`（JSON）承载厂商私有参数。
- `expire_time`：证书到期时间，8 位 `yyyyMMdd` 字符串（如 `20261231`），空串表示未设置；与 `create_time` / `update_time` 的时间戳类型不同。
- `status`：启用 / 禁用；`id`：编号（插件统一用数字 id 引用）。
- 同一张证书可被 `encrypt_cert_name` 与 `sign_cert_name` 同时引用（不区分用途）。

## 4. 规则绑定（`gw_forward_rule`）

证书引用在转发规则上，不在端口配置上：

- `encrypt_cert_name` / `sign_cert_name`：按 `gw_certificate_info.cert_name` 引用。
- `encrypt_mode` / `sign_mode`：`0` 不启用、`1` 加密/加签、`2` 解密/解签。
- `PluginContextImpl.fillCertIds()` 在 `matchRule()` / `listRules()` 返回前解析为 `ForwardRule.encryptCertId` / `signCertId`，插件可直接 `ctx.encrypt(certId, ...)`。

## 5. API 契约

### 5.1 TcpPlugin 默认方法（兼容入口，网关不自动调用）

```java
default byte[]   sign(byte[] msg, CertificateContext ctx)    throws Exception;
default byte[]   decrypt(byte[] msg, CertificateContext ctx) throws Exception;
default byte[]   encrypt(byte[] msg, CertificateContext ctx) throws Exception;
default boolean  verify(byte[] msg, CertificateContext ctx)  throws Exception;
```

标准插件继承即用；个性化插件可覆写（参数 `ctx` 只含 `certId`，无 password）。

### 5.2 PluginContext（handle 内按编号调托管加解密）

```java
byte[]   sign(long certId, byte[] msg)    throws Exception;
byte[]   decrypt(long certId, byte[] msg) throws Exception;
byte[]   encrypt(long certId, byte[] msg) throws Exception;
boolean  verify(long certId, byte[] msg)  throws Exception;
```

### 5.3 CertificateContext（引用 DTO）

字段：`certId`、`certType`、`certName`。不含 `serverUrl / username / password / certDn / certSn / ext`。

## 6. 网关实现

### 6.1 CryptoService（plugin-api 接口）

```java
byte[]  sign(long certId, byte[] msg)    throws Exception;
byte[]  decrypt(long certId, byte[] msg) throws Exception;
byte[]  encrypt(long certId, byte[] msg) throws Exception;
boolean verify(long certId, byte[] msg)  throws Exception;
```

### 6.2 CryptoServiceImpl

- 持有 `CertificateInfoDao` + `CryptoDeviceClientFactory`（按 `vendor` 路由）。
- `sign/verify`：按 `certId` 查证书（校验 `cert_type` 与 `status`）→ 用 `vendor` 取 `SigningMachineClient` → 调用。
- `encrypt/decrypt`：同理取 `EncryptionMachineClient`。
- 查不到 / 禁用 / 类型不符 / 无对应厂商实现 → 抛清晰异常。

### 6.3 设备客户端扩展点

```java
public interface SigningMachineClient {
    String vendor();
    byte[]  sign(CertificateInfo info, byte[] msg)   throws Exception;
    boolean verify(CertificateInfo info, byte[] msg) throws Exception;
}
public interface EncryptionMachineClient {
    String vendor();
    byte[] encrypt(CertificateInfo info, byte[] msg) throws Exception;
    byte[] decrypt(CertificateInfo info, byte[] msg) throws Exception;
}
```

- 厂商名大小写/空白归一化，避免配置写法不一致导致路由失败。
- 未对接前用 `UnsupportedSigningClient` / `UnsupportedEncryptionClient` 占位，抛 `UnsupportedOperationException`。
- 新增厂商 = 新增一个实现类 + 在 `AppConfig.cryptoService()` 注册。

### 6.4 注册

`AppConfig.cryptoService()`：构造 `CryptoDeviceClientFactory` 并注册厂商实现（含占位）→ 构造 `CryptoServiceImpl(certificateInfoDao, factory)` → `CryptoServiceRegistry.setInstance(service)`。

## 7. 调用链路（与当前 pipeline 一致）

```
入站：HttpServerCodec → HttpObjectAggregator → HttpServerHandler → BIZ_POOL → plugin.handle()
插件内：按 rule.signMode / encryptMode 调 ctx.sign / encrypt / verify / decrypt
       → CryptoServiceRegistry → CryptoServiceImpl → 按 vendor 路由 → 厂商设备客户端
```

pipeline 中不自动触发任何加解密 handler；开关由插件在 `handle()` 内自行判断。

## 8. 数据库初始化

程序启动**不会**自动执行建表脚本。部署前需手动执行：

- SQLite：`gateway/src/main/resources/sql/init_sqlite.sql`
- 达梦 DM8：`gateway/src/main/resources/sql/init_dm8.sql`（驱动 `com.dameng:DmJdbcDriver18:8.1.3.140`）

证书相关 schema：`gw_certificate_info.vendor`、`gw_forward_rule.encrypt_cert_name` / `sign_cert_name`。端口表中不存在证书引用列。

## 9. 安全收益

- 插件只见 `certId`，不见 `password / serverUrl`。
- 设备凭据集中在网关 + DB，便于轮换、审计、统一管控。
- `CertificateContext` 不携带任何敏感字段。

## 10. 实现清单

- [x] `CertificateContext` 瘦身（仅 `certId / certType / certName`）
- [x] `CertificateInfo` 新增 `vendor`
- [x] `CryptoService` 接口 + `CryptoServiceRegistry`
- [x] `TcpPlugin` / `PluginContext` 的托管加解密入口
- [x] `CryptoServiceImpl`（按 `cert_type` 校验、按 `vendor` 路由）
- [x] `SigningMachineClient` / `EncryptionMachineClient` 接口与占位实现
- [x] `CryptoDeviceClientFactory`（vendor 归一化）
- [x] `AppConfig` 装配并注册 `CryptoService`
- [x] `ForwardRule.encryptCertId` / `signCertId` 由网关解析
- [x] `init_sqlite.sql` / `init_dm8.sql` 同步 schema
- [ ] 厂商设备线协议对接（独立任务，占位实现已可编译运行）

## 11. 兼容性提醒

- 占位设备客户端未实现时，启用加解密会抛清晰异常（非静默透传），便于联调。
- 证书引用在规则表而非端口表；旧端口内联字段（如历史方案中的 `sign_cert_id` 等）在当前 schema 中不存在，无需迁移。
