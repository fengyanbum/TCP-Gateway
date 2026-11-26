# TCP-Gateway 插件开发与使用规范

> 适用版本：Java 11 / Netty 4.2.x
> 核心接口：`plugin.TcpPlugin`
> 加载机制：`URLClassLoader` 动态加载外部 JAR，连接级隔离 + 热更新

---

## 一、插件是什么

TCP-Gateway 本身只负责**网络 I/O、分包、加解密/签名管道的调度**，真正的业务逻辑（以及可选的加解密、签名实现）全部由**插件**提供。

一个插件就是一个实现了 `plugin.TcpPlugin` 接口的 Java 类，打包成独立 JAR，通过管理 API 注册到某个监听端口。网关在**每个 TCP 连接建立时**把当前端口绑定的插件实例挂到该连接上（连接级隔离），后续该连接的所有数据都交给这个插件处理。

```
客户端 <──TCP──> [网关端口 N] ──绑定──> 插件实例（你写的 JAR）
```

---

## 二、如何获取插件接口（plugin-api 独立模块）

网关已将插件契约接口抽离为独立 Maven 模块 **`plugin-api`**，开发者在编译期继承它即可，运行时由网关通过 `URLClassLoader` 父加载器提供同一份类（保证 `instanceof` 通过、热更新生效）。

### 2.1 工程结构

```
TCP-Gateway/                 (根 pom，packaging=pom，聚合多模块)
├── pom.xml
├── plugin-api/              ← 插件开发 SDK（你要依赖的）
│   └── src/main/java/
│       ├── plugin/          TcpPlugin / PluginContext / Forward* / Server* / CryptoService*
│       └── model/CertificateContext.java
├── gateway/                 ← 网关核心实现（含 plugin-api 的 compile 依赖）
└── plugin-examples/         ← 第三方插件开发示例（独立工程，非网关 reactor）
    └── sample-plugin/       DemoPlugin + 打包配置（provided 依赖 plugin-api + shade）
```

- Maven 坐标：`com.baiym:plugin-api:1.0-SNAPSHOT`
- 零第三方依赖（仅 JDK），可独立分发给插件开发者。

### 2.2 开发者引入方式

**方式 A（推荐，长期）：安装 plugin-api 到本地仓库后 provided 依赖**

```bash
# 在网关工程根目录，仅安装契约模块（含父 pom）
mvn install -pl plugin-api -am -DskipTests
```

```xml
<!-- 你的插件工程 pom.xml -->
<dependencies>
    <!-- 铁律：契约接口必须 provided，绝不能打进 fat-jar -->
    <dependency>
        <groupId>com.baiym</groupId>
        <artifactId>plugin-api</artifactId>
        <version>1.0-SNAPSHOT</version>
        <scope>provided</scope>
    </dependency>
    <!-- 插件自有第三方依赖用 compile，会被打进 fat-jar -->
</dependencies>
```

**方式 B（临时）：直接依赖网关产物**

```xml
<dependency>
    <groupId>com.baiym</groupId>
    <artifactId>gateway</artifactId>
    <version>1.0-SNAPSHOT</version>
    <scope>provided</scope>
</dependency>
```

> 不推荐：会引入 Netty / fastjson 等传递依赖，且耦合网关内部实现。仅在你还没 `mvn install plugin-api` 时临时使用。

### 2.3 铁律（务必遵守）

1. **插件 JAR 禁止把 `plugin-api` 打进去**（用 `provided`）。否则运行时出现两份 `plugin.TcpPlugin` → `instanceof` 失败 → 报"插件未实现 TcpPlugin"。
2. **插件自有第三方依赖必须打进 fat-jar**（`compile` + shade/assembly），否则运行时 `ClassNotFound`。
3. 包名必须保持 `plugin.*` / `model.CertificateContext`，不要改包名（改了就不再是网关那份类）。

### 2.4 示例工程

参考 `plugin-examples/sample-plugin/`（已验证可编译、可打包、`instanceof plugin.TcpPlugin == true`）：

```bash
# 构建示例插件（需先 2.2-A 安装 plugin-api）
mvn -f plugin-examples/sample-plugin/pom.xml package
# 产物：plugin-examples/sample-plugin/target/sample-plugin.jar（不含 plugin/* 类）
```

详见 `PLUGIN_SDK.md`（契约文档与编译步骤）。

---

## 三、TcpPlugin 接口契约

```java
package plugin;

import model.CertificateContext;

public interface TcpPlugin {

    // 业务处理（必须实现）
    byte[] handle(byte[] msg) throws Exception;

    // 验签（可选，默认委托网关托管的 CryptoService）
    default boolean verify(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().verify(ctx.certId, msg);
    }

    // 签名（可选，默认委托网关托管的 CryptoService）
    default byte[] sign(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().sign(ctx.certId, msg);
    }

    // 解密（可选，默认委托网关托管的 CryptoService）
    default byte[] decrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().decrypt(ctx.certId, msg);
    }

    // 加密（可选，默认委托网关托管的 CryptoService）
    default byte[] encrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return CryptoServiceRegistry.getInstance().encrypt(ctx.certId, msg);
    }
}
```

> ⚠️ **证书统一管理（默认实现的变化）**：4 个密码学方法默认**不再是"原样返回"**，而是委托网关内置的 `CryptoService`——标准插件"什么都不写"即获得托管的加解密/加验签。插件全程只拿到 `CertificateContext.certId`（证书编号），**绝不见 password / serverURL**。需要个性化加解密时，直接覆写对应方法即可。

### 方法说明与调用时机

| 方法 | 必选 | 方向 | 调用条件 | 入参 | 返回值语义 |
|------|------|------|----------|------|-----------|
| `handle` | ✅ 必须 | 入站→出站 | 每条完整消息 | 解密/验签后的明文 `byte[]` | 响应体；返回 `null` 表示**不回包**（BusinessHandler 会跳过写出） |
| `verify` | 可选 | 入站 | `needVerify=true` | 收到的原始报文 | `true` 放行，`false` 视为验签失败 |
| `decrypt` | 可选 | 入站 | `needDecrypt=true` | 验签后的报文 | 解密后的明文；**不可返回 null**（返回 null 会关连接） |
| `encrypt` | 可选 | 出站 | `needEncrypt=true` | `handle` 返回的响应体 | 密文 |
| `sign` | 可选 | 出站 | `needSign=true` | 加密后的报文 | 加签后的报文 |

> ⚠️ 只有 `handle` 是必须实现的。其余四个是 `default` 方法，不重写就是透传/放行。是否被调用由端口配置的 `needXxx` 开关决定。

---

## 四、消息处理链路（务必理解方向）

Netty pipeline 的入站从 head→tail，出站从 tail→head。网关的处理链（`ServerChannelInitializer`）如下：

```
              ┌──────────────── 入站(请求) ────────────────┐
   socket → FrameDecoder → ByteArrayDecoder → VerifyHandler → DecryptHandler → BusinessHandler
           (拆长度头)        (转 byte[])       verify()        decrypt()        handle()
                                                                                   │
              ┌──────────────── 出站(响应) ────────────────┐                       │
   socket ← ByteArrayEncoder ← SignHandler ← EncryptHandler ←───────────────────┘
           (加长度头)          sign()         encrypt()
```

**一次完整往返，插件方法被调用的顺序是：**

1. `verify(原始报文)` — 验签（needVerify）
2. `decrypt(报文)` — 解密（needDecrypt）
3. `handle(明文)` — 业务处理，产出响应体
4. `encrypt(响应体)` — 加密（needEncrypt）
5. `sign(密文)` — 加签（needSign）

即：**入站 verify → decrypt → handle，出站 encrypt → sign**。加密与签名是对称配对的（sign 对应 verify，encrypt 对应 decrypt）。

> 关键：出站 handler 在 pipeline 中排在 `BusinessHandler` **之前**（更靠近 head），这样 `ctx.writeAndFlush()` 反向传播时才能命中 encrypt/sign/加长度头。这是之前修复的严重 bug，插件开发者无需关心，但不要在自定义逻辑里绕过 `writeAndFlush`。

---

## 五、CertificateContext（证书引用 DTO）

`verify/sign/decrypt/encrypt` 的第二个参数 `CertificateContext` 由网关根据端口配置**自动构建为"编号引用"**，插件只持有证书编号，敏感信息（password / serverURL 等）只在网关内部流动：

```java
public class CertificateContext {
    public long   certId;    // 唯一引用，对应 certificate_info.id
    public String certType;  // SIGN / ENCRYPT（可选，调试用）
    public String certName;  // 证书名称（可选，调试用）
}
```

字段来源（`PortConfig`）：

- **签名类**（`verify`/`sign`）：`signCertId`（指向 `certificate_info.id`，该记录 `cert_type=SIGN`）
- **加密类**（`decrypt`/`encrypt`）：`encryptCertId`（指向 `certificate_info.id`，该记录 `cert_type=ENCRYPT`）

证书对应的设备连接（serverURL / password / 厂商等）统一存于 `certificate_info` 表，由网关注册的 `CryptoService` 按编号查表并路由到对应厂商设备客户端，**插件无需也无法拿到这些凭据**。

---

## 六、证书托管用法（standard / custom）

### 5.1 标准插件：开箱即用

什么都不写，4 个密码学方法默认委托网关 `CryptoService`：

1. 端口配置 `needDecrypt/needEncrypt/needVerify/needSign` 打开；
2. 端口 `signCertId` / `encryptCertId` 填上对应 `certificate_info.id`（记录需启用、且类型匹配）；
3. 启动后，报文自动经过对应厂商的加密机/签名机。

### 5.2 在 handle() 内主动调用托管加解密

`PluginContext` 提供按编号调用的四个方法（等价"传编号 → 网关自动读证书 → 调设备"）：

```java
byte[] sign(long certId, byte[] msg)    throws Exception;
byte[] decrypt(long certId, byte[] msg) throws Exception;
byte[] encrypt(long certId, byte[] msg) throws Exception;
boolean verify(long certId, byte[] msg)    throws Exception;
```

```java
// 在 handle() 内
byte[] signed = ctx.sign(certId, payload);   // certId 来自端口配置或业务逻辑
```

### 5.3 个性化插件：覆写默认方法

若某端口需要特殊的加解密/加验签逻辑，直接覆写对应方法即可（仍只能拿到 `certId`，无 password）：

```java
@Override
public byte[] decrypt(byte[] msg, CertificateContext ctx) throws Exception {
    // 自定义逻辑，例如本地算法；ctx.certId 是证书编号
    return myCustomDecrypt(msg, ctx.certId);
}
```

### 5.4 设备线协议（厂商实现） = 扩展点

网关内置 `CryptoServiceImpl` + `CryptoDeviceClientFactory`，按 `certificate_info.vendor` 路由到对应厂商实现。新增厂商只需：

1. 实现 `SigningMachineClient` / `EncryptionMachineClient`（含 `vendor()`）；
2. 在 `Bootstrap` 注册一行 `cryptoFactory.register(new XxxClient());`

**无需改动** `CryptoService`、插件或管道。未对接协议的厂商以占位实现抛清晰异常（`UnsupportedOperationException`），便于定位，而非静默透传。

---

## 七、开发一个插件

### 1. 建工程

用 Maven/Gradle 建独立工程，**只需依赖网关的接口相关类**（`TcpPlugin`、`CertificateContext`），且 scope 设为 `provided`——运行时由网关的父 ClassLoader 提供，不要打进 JAR。

```xml
<dependency>
    <groupId>com.yourorg</groupId>
    <artifactId>tcp-gateway</artifactId>
    <version>1.0.0</version>
    <scope>provided</scope>
</dependency>
```

> 若网关未发布到私服，可把 `TcpPlugin.java` / `CertificateContext.java` 复制到插件工程编译（保持包名 `plugin` / `model` 完全一致），但打包时**排除**这两个类，避免与网关的类冲突。

### 2. 实现接口

```java
package com.yourorg.plugin;

import model.CertificateContext;
import plugin.TcpPlugin;
import java.nio.charset.StandardCharsets;

public class EchoPlugin implements TcpPlugin {

    // 必须：无参构造（网关用 getDeclaredConstructor().newInstance() 实例化）
    public EchoPlugin() {}

    @Override
    public byte[] handle(byte[] msg) throws Exception {
        String req = new String(msg, StandardCharsets.UTF_8);
        String resp = "echo: " + req;
        return resp.getBytes(StandardCharsets.UTF_8);
    }

    // 可选：接入真实加密机时重写（仍只能拿到证书编号 ctx.certId）
    @Override
    public byte[] decrypt(byte[] msg, CertificateContext ctx) throws Exception {
        // 自定义逻辑；ctx.certId 是证书编号，敏感凭据由网关托管
        return msg;
    }

    @Override
    public byte[] encrypt(byte[] msg, CertificateContext ctx) throws Exception {
        return msg;
    }
}
```

### 3. 打包

打成普通 JAR（`mvn package`），产物如 `echo-plugin-1.0.0.jar`，放到网关可访问的路径，例如 `/opt/gateway/plugins/echo-plugin.jar`。

---

## 八、强制约束（不满足会加载失败或运行异常）

1. **必须有 public 无参构造函数**。网关用 `clazz.getDeclaredConstructor().newInstance()` 实例化，没有无参构造直接抛异常。
2. **必须 `implements plugin.TcpPlugin`**，否则加载时抛 `插件未实现 TcpPlugin`。
3. **`handle` 可返回 null**（表示不回包），但 **`decrypt` 不可返回 null**（会被判为解密失败并关闭连接）。
4. **线程安全**：同一端口的所有连接**共享同一个插件实例**（连接建立时把 holder 里的实例引用挂到连接上）。插件成员变量若有可变状态，必须自行保证并发安全；推荐**无状态**实现。
5. **不要在插件里持有 Netty 的 `Channel`/`ctx`**，也不要缓存跨连接的状态。
6. **依赖隔离**：插件的第三方依赖需打进插件 JAR（fat-jar）或放到 classpath；每个插件用独立 `URLClassLoader` 加载，父加载器是网关的 AppClassLoader。避免与网关已有依赖（Netty、fastjson2、slf4j）版本冲突。
7. **异常处理**：`handle` 抛异常会向上传播导致连接异常关闭；建议在插件内 try/catch 并返回业务错误码报文。
8. **入参/返回都是 `byte[]`**：分包由网关的长度头解码器负责，插件拿到的是**一条完整消息**的字节，不需要自己处理粘包/拆包。

---

## 九、注册与使用（管理 API）

管理端为 JDK 内置 HttpServer，**默认仅绑定 `127.0.0.1:9000`**（`DefaultParam.HTTP_ADMIN`）。若 `ADMIN_TOKEN` 非空，所有请求需带令牌（query 参数 `token=xxx` 或请求头 `X-Admin-Token: xxx`）。

| 方法 | 路径 | 参数 | 说明 |
|------|------|------|------|
| 保存/更新配置并启动 | `POST /update` | body: PortConfig(JSON) | 不存在则创建启动，存在则热更新 |
| 启动 | `POST /start` | `?port=8001,8002`（省略=全量启用项） | 已运行的端口走热更新 |
| 停止 | `POST /stop` | `?port=8001`（省略=全部） | |
| 列表/状态 | `GET /list` | 无 | 返回各端口运行状态 |

### 注册一个插件端口

```bash
curl -X POST http://127.0.0.1:9000/update \
  -H 'Content-Type: application/json' \
  -d '{
    "port": 8001,
    "jarPath": "/opt/gateway/plugins/echo-plugin.jar",
    "className": "com.yourorg.plugin.EchoPlugin",
    "lengthHeaderLength": 2,
    "needDecrypt": false,
    "needEncrypt": false,
    "needVerify": false,
    "needSign": false,
    "status": 1
  }'
```

若配了 token：`curl ... 'http://127.0.0.1:9000/update?token=xxx'` 或加 `-H 'X-Admin-Token: xxx'`。

### 热更新（改插件 JAR / 换实现）

替换 JAR 文件（建议改文件名带版本，如 `echo-plugin-v2.jar`）后，再次 `POST /update` 或 `POST /start?port=8001`：

```bash
curl -X POST http://127.0.0.1:9000/update \
  -H 'Content-Type: application/json' \
  -d '{"port":8001,"jarPath":"/opt/gateway/plugins/echo-plugin-v2.jar","className":"com.yourorg.plugin.EchoPlugin","status":1}'
```

**热更新语义（连接级隔离）**：

- 新连接 → 使用新插件实例；
- 已建立的旧连接 → 继续用旧插件实例，直到断开；
- 旧 `URLClassLoader` 在 swap 后由网关负责 `close()`，释放类元数据与 JAR 文件句柄。

> Windows 下若用同名 JAR 覆盖，可能因旧 ClassLoader 未及时释放而锁文件；**建议每次发布用新文件名**。

---

## 十、PortConfig 字段参考

| 字段 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `port` | int | — | 监听端口（必填，>0） |
| `jarPath` | String | — | 插件 JAR 绝对路径（必填） |
| `className` | String | — | 插件全限定类名（必填） |
| `lengthHeaderLength` | int | 2 | 长度头字节数：`0`=无长度头整帧透传（RawFrameDecoder），`2`/`4`=定长头。**不接受其它值** |
| `needDecrypt` | boolean | true | 是否调用 `decrypt` |
| `needEncrypt` | boolean | true | 是否调用 `encrypt` |
| `needVerify` | boolean | true | 是否调用 `verify` |
| `needSign` | boolean | true | 是否调用 `sign` |
| `signCertId` | long | 0 | 签名证书引用，指向 `certificate_info.id`（`cert_type=SIGN`，启用态） |
| `encryptCertId` | long | 0 | 加密证书引用，指向 `certificate_info.id`（`cert_type=ENCRYPT`，启用态） |
| `status` | int | 1 | 1=启用(ACTIVE)，0=停用 |

> ⚠️ **长度头**：Netty 的 `LengthFieldBasedFrameDecoder` 只接受 `1/2/3/4/8` 字节长度字段。网关约定用 `2`/`4`；`0` 是特殊值，走 `RawFrameDecoder` 整帧透传（适合无固定协议头的场景）。不要填 1/3/8 之外的非法值。
> 最大帧长 10MB（`DefaultParam.NETTY.MAX_FRAME_LENGTH`）。

---

## 十一、最佳实践与常见坑

**推荐做法**
- 插件保持**无状态**，`handle` 内不写共享可变字段。
- 加解密/签名对接外部服务时做好超时与重试，避免阻塞 Netty 线程；重 I/O 场景考虑内部线程池。
- 返回业务错误时用**约定的错误码报文**，而不是抛异常关连接。
- 发布新版本用**新 JAR 文件名**，便于回滚与避免文件锁。
- 上线前用小流量端口验证 `lengthHeaderLength` 与客户端协议一致。

**常见坑**
- ❌ 忘记无参构造 → 加载即失败。
- ❌ `className` 写成文件名或漏包名 → `ClassNotFoundException`。
- ❌ `decrypt` 返回 null → 连接被关闭。
- ❌ 把 Netty/fastjson 等打进插件 fat-jar 且版本不一致 → 类冲突。
- ❌ 客户端未按 `lengthHeaderLength` 加长度头 → 分包错乱或连接卡住。
- ❌ 在 `handle` 里做长耗时同步调用 → 拖垮 worker 线程，影响同端口其它连接。

---

## 十二、最小可用示例回顾

1. 写 `EchoPlugin implements TcpPlugin`，实现 `handle`，无参构造。
2. `mvn package` → `echo-plugin.jar`，放到 `/opt/gateway/plugins/`。
3. `POST /update` 注册端口 8001，`needXxx` 全 false（先跑通业务）。
4. `telnet 127.0.0.1 8001` 或写客户端（按 2 字节长度头），发消息看到 `echo: ...`。
5. 需要加解密/签名时，把 `needDecrypt/needEncrypt/needVerify/needSign` 打开，并在 `certificate_info` 配好证书设备（含 `vendor`），端口填 `signCertId` / `encryptCertId` 指向对应记录；标准插件无需写加解密代码即生效。
