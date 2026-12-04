# TCP-Gateway 插件开发与使用规范

> 适用版本：Java 11 / Netty 4.2.x
> 核心接口：`plugin.TcpPlugin`
> 加载机制：`URLClassLoader` 动态加载外部 JAR，连接级隔离 + 热更新

---

## 一、插件是什么

TCP-Gateway 本身只负责**HTTP 编解码/聚合与插件调度**，真正的业务逻辑（以及可选的加解密、签名实现）全部由**插件**提供；加解密/验签由插件在 `handle()` 内按规则主动调用托管能力。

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

- Maven 坐标：`com.baiym.gateway:plugin-api:1.0-SNAPSHOT`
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
        <groupId>com.baiym.gateway</groupId>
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
    <groupId>com.baiym.gateway</groupId>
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
4. **日志统一走网关**：插件只用 `provided` 的 `slf4j-api`，通过 `LoggerFactory.getLogger(...)` 打日志；**禁止把 `logback-classic` / `log4j-slf4j-impl` / `slf4j-simple` 等任何日志实现打进插件 JAR**。插件与网关共享同一个 `LoggerContext`，日志统一输出到网关的控制台和 `logs/tcp-gateway*.log`（不生成插件独立文件）。网关在调用 `handle()` 前写入 MDC `port` / `plugin` / `remoteIp`，插件日志会自动带上这些字段。
   > 不使用 `java.util.logging` 或 `System.out`：前者虽有桥接但多一层转换开销，后者绕开日志框架不受级别/文件管理。
> **接口要求**：必须实现 `HttpResponse handle(HttpRequest http, RequestContext request)`（无兼容重载）；网关已完成 HTTP 解析，`RequestContext` 携带真实 IP / 直连 IP 等。该条由编译期保证（签名不匹配则 `instanceof TcpPlugin` 不成立），不在 JAR 静态校验范围内。

> ⚠️ **网关在加载插件 JAR 前会自动执行上述四条铁律的静态校验**（`core.PluginJarValidator`）：
> - 检查 JAR 条目：禁止打包 `plugin/*`、`model/CertificateContext`、任何 `org/slf4j/*` 与日志实现类/binding；
> - 检查 class 常量池引用的类：必须能在插件 JAR 内或网关 classpath 中找到（依赖必须打进 fat-jar）；
> - 任一项不通过即**拒绝加载**，启动/热更新接口返回明确错误原因，请按提示修正后重新打包。
>
> 该校验是纯静态的，不执行插件代码；也会检出"把契约类改成其他包名"的副本。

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

    // 业务处理（必须实现）：HTTP DTO + 请求上下文（真实 IP/端口等）
    HttpResponse handle(HttpRequest http, RequestContext request) throws Exception;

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

### 方法说明与调用时机（v2 架构）

| 方法 | 必选 | 谁调用 | 入参 | 返回值语义 |
|------|------|--------|------|-----------|
| `handle(HttpRequest, RequestContext)` | ✅ 必须 | **网关** `HttpServerHandler` 每条 HTTP 请求调用一次 | ①`HttpRequest`：method / path / headers / body（HTTP 已解析）；②`RequestContext`：真实 IP / 直连 IP / 端口 / channelId | 返回 `HttpResponse`（status/headers/body）；返回 `null` 网关回空 200 |
| `init(ctx)` | 可选 | 网关在插件加载/热更新时调用一次 | `PluginContext`（规则查询/socket 转发/证书加解密能力） | 无返回值；通常保存 `ctx` 引用供 `handle()` 使用 |
| `resolveStatusCode(body)` | 可选 | 仅当后端 HTTP 状态行无法解析时降级调用 | 后端响应体 | 状态码；默认非空=200、空=404。正常情况 `ForwardResult.statusCode` 直接取后端 HTTP 状态码 |
| `isSuccess(code)` | 可选 | 网关在多目标聚合时调用 | `resolveStatusCode` 的结果 | `true` 视为成功；默认 2xx |
| `verify` / `sign` / `decrypt` / `encrypt` | 可选 | **网关不再自动调用**。插件如需使用，须在 `handle()` 内主动调用对应的 `ctx.verify/sign/decrypt/encrypt` | — | 默认委托网关托管的 `CryptoService`；是否启用由 `rule.signMode` / `rule.encryptMode` 决定 |

> ⚠️ 只有 `handle` 是必须实现的。其余都是 `default` 方法。**注意四个密码学 default 方法仅保留为兼容接口，网关不会自动调用**；v2 下加解密决策和调用都在 `handle()` 内由插件按规则完成。

---

### 3.1 HTTP DTO 与 RequestContext

插件接口使用网关自定义的零依赖 DTO：`plugin.HttpRequest`（method/path/headers/body）与 `plugin.HttpResponse`（status/headers/body）。网关负责 HTTP 编解码与 FullHttpRequest 转换，插件不依赖 Netty。

`handle(HttpRequest http, RequestContext request)` 的第二个参数由网关构造，每次请求新建：

| 字段 | 类型 | 来源 | 说明 |
|------|------|------|------|
| `remoteIp` | `String` | **X-Forwarded-For 第一个 IP > X-Real-IP > TCP 直连** | 真实客户端 IP（七层 nginx 反代场景可靠）；不做反向 DNS |
| `directIp` | `String` | TCP `remoteAddress` | 直连对端 IP（nginx 地址），便于与真实 IP 对比 |
| `remotePort` | `int` | TCP `remoteAddress` | 直连端口 |
| `localPort` | `int` | TCP `localAddress` | 网关监听端口 |
| `channelId` | `String` | Netty `channel.id()` | 连接标识 |
| `remoteMac` | `String` | **插件填写** | 可选。TCP 不携带对端 MAC，网关默认空串；需要时由 HTTP 头/报文携带，插件解析后写回 |
| `method` / `url` | `String` | 网关从 `HttpRequest` 预填 | 插件可覆盖 |
| `attributes` | `Map<String,Object>` | 插件自由使用 | 同一请求内共享数据 |

> ⚠️ **PROXY protocol（四层 nginx）本次不处理**，后续单独讨论。当前真实 IP 解析优先级为 XFF > X-Real-IP > 直连。
>
> ⚠️ **关于 MAC**：TCP 不携带对端 MAC，网关也不提供本机 MAC 工具。业务强依赖客户端 MAC 时，由客户端在 HTTP 头中携带，插件解析后写入 `request.remoteMac`。

---

## 四、消息处理链路（务必理解方向）

网关是**标准 HTTP 服务器**：pipeline 用 `HttpServerCodec` + `HttpObjectAggregator`（10MB），业务 handler 为 `HttpServerHandler`。加解密/加验签仍下沉到插件按规则执行，pipeline 中无 Sign/Verify/Encrypt/Decrypt handler。

```
              ┌──────────────── 入站(HTTP 请求) ────────────────┐
   socket → HttpServerCodec → HttpObjectAggregator → HttpServerHandler
              (HTTP 编解码)       (聚合成 FullHttpRequest)    plugin.handle(http, request)
                                                                   │
              ┌──────────────── 出站(HTTP 响应) ────────────────┐  │
   socket ← HttpServerCodec ←── ctx.writeAndFlush(FullHttpResponse) ┘
```

`ServerChannelInitializer.initChannel()` 在**每条连接建立时**执行，装配 HTTP pipeline 并绑定插件与 `PluginContext`。

**一次完整往返（以需要转发的请求为例）：**

1. **入站**：Netty 解析 HTTP → `HttpServerHandler` 把 `FullHttpRequest` 转成 `HttpRequest`/`RequestContext` DTO → offload 到业务线程池 → 设置 MDC(`port`/`plugin`/`remoteIp`/`method`/`uri`) → 调用 `plugin.handle(http, request)`
2. **插件内部**：
   - 用 `http.path` / `http.method` / `http.headers` / `http.body` 做决策
   - `ctx.matchRule(http.path)` 取规则 → 按需 `ctx.sign/encrypt` → `ctx.forward(...)` → `ctx.verify/decrypt`
   - 返回 `HttpResponse`（可带 status/headers/body）
3. **出站**：`HttpServerHandler` 把 `HttpResponse` 转成 `FullHttpResponse`（设置 Content-Length、Connection keep-alive）→ `ctx.writeAndFlush`
4. **清理**：`finally` 中 `MDC.clear()`

**关键理解（与旧架构的区别）：**

- **方向**：对后端是"请求出站先签后加密、响应入站先验签后解密"；对客户端的返回报文**不经过**上述加解密，除非插件在 `handle()` 里自行处理。
- **TcpPlugin 的四个 default 密码学方法不再被网关自动调用**（`needXxx` 开关已随旧架构移除）。插件如果要加解密/加验签，必须**在 `handle()` 内主动调用 `ctx.sign/encrypt/verify/decrypt`**，并自行按 `rule.signMode` / `rule.encryptMode` 判断方向与是否启用。
- **socket 相关操作全部在网关**：插件只做决策（要不要转发、发给谁、策略/超时），不 `new Socket()`。
- **插件不要直接操作 Netty Channel**，只返回 `HttpResponse`，由网关统一写出。`HttpResponse.body` 会被拷进 `ByteBuf`，插件返回的 byte[] 可安全复用。

---

## 五、CertificateContext（证书引用 DTO）

`verify/sign/decrypt/encrypt` 的第二个参数 `CertificateContext` 由网关根据端口配置**自动构建为"编号引用"**，插件只持有证书编号，敏感信息（password / serverURL 等）只在网关内部流动：

```java
public class CertificateContext {
    public long   certId;    // 唯一引用，对应 gw_certificate_info.id
    public String certType;  // SIGN / ENCRYPT（可选，调试用）
    public String certName;  // 证书名称（可选，调试用）
}
```

字段来源（`ForwardRule`，由 `ctx.matchRule(url)` 返回）：

- **签名类**（`verify`/`sign`）：`rule.signCertId`（网关由 `rule.signCertName` 解析得到）
- **加密类**（`decrypt`/`encrypt`）：`rule.encryptCertId`（网关由 `rule.encryptCertName` 解析得到）

证书对应的设备连接（serverURL / password / 厂商等）统一存于 `gw_certificate_info` 表，由网关注册的 `CryptoService` 按编号查表并路由到对应厂商设备客户端，**插件无需也无法拿到这些凭据**。证书按 url 规则绑定，不同 url 可使用不同证书（或不使用）。

---

## 六、证书托管用法（standard / custom）

### 5.1 按规则绑定证书（新架构）

证书不再挂在端口上，而是绑定在 `gw_forward_rule`：

1. 在 `gw_certificate_info` 配好证书设备（含 `vendor`）；
2. 通过 `/rule/add` 配置转发规则，填 `encryptCertName`/`signCertName`（证书名称）与 `encryptMode`/`signMode`（0不启用/1加密加签/2解密解签）；
3. 插件在 `handle()` 内 `ctx.matchRule(url)` 拿到规则（含网关解析好的 `encryptCertId`/`signCertId`），按需调用 `ctx.encrypt/sign`，无需自己读证书表。

> 旧的 pipeline 自动加解密 handler（Sign/Verify/Encrypt/Decrypt）已移除——一个端口按 url 走不同规则、不同证书，加解密只能由插件在 `handle()` 内按规则决定。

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

网关内置 `CryptoServiceImpl` + `CryptoDeviceClientFactory`，按 `gw_certificate_info.vendor` 路由到对应厂商实现。新增厂商只需：

1. 实现 `SigningMachineClient` / `EncryptionMachineClient`（含 `vendor()`）；
2. 在 `AppConfig.cryptoService()` 注册一行 `cryptoFactory.register(new XxxClient());`

**无需改动** `CryptoService`、插件或管道。未对接协议的厂商以占位实现抛清晰异常（`UnsupportedOperationException`），便于定位，而非静默透传。

---

## 七、开发一个插件

### 1. 建工程

用 Maven/Gradle 建独立工程，依赖 `plugin-api`（包含 `TcpPlugin`、`PluginContext`、`HttpRequest` 等契约类），scope 设为 `provided`——运行时由网关的父 ClassLoader 提供，不要打进 JAR。

```xml
<dependency>
    <groupId>com.baiym.gateway</groupId>
    <artifactId>plugin-api</artifactId>
    <version>1.0-SNAPSHOT</version>
    <scope>provided</scope>
</dependency>
```

> 若未发布到私服，可先在本地安装 `plugin-api` 模块（`mvn -pl plugin-api install`），再按上述坐标依赖。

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
    public HttpResponse handle(HttpRequest http, RequestContext request) throws Exception {
        String resp = "echo: " + http.bodyText(StandardCharsets.UTF_8);
        return HttpResponse.ok(resp);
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

打成普通 JAR（`mvn package`），产物如 `echo-plugin-1.0.0.jar`，放到网关的插件目录（`gateway.plugin-dir`，默认 `plugins/`，相对启动工作目录）。配置 `jarPath` 时写文件名 `echo-plugin-1.0.0.jar` 即可；也可写绝对路径（兼容既有部署）。

---

## 八、强制约束（不满足会加载失败或运行异常）

1. **必须有 public 无参构造函数**。网关用 `clazz.getDeclaredConstructor().newInstance()` 实例化，没有无参构造直接抛异常。
2. **必须 `implements plugin.TcpPlugin`**，否则加载时抛 `插件未实现 TcpPlugin`。
3. **`handle` 可返回 null**（表示不回包）。四个密码学方法是可选覆写点，网关不自动调用；返回值约定由插件自行负责。
4. **线程安全**：同一端口的所有连接**共享同一个插件实例**（连接建立时把 holder 里的实例引用挂到连接上）。插件成员变量若有可变状态，必须自行保证并发安全；推荐**无状态**实现。
5. **不要在插件里持有 Netty 的 `Channel`/`ctx`**，也不要缓存跨连接的状态。
6. **依赖隔离**：插件的第三方依赖需打进插件 JAR（fat-jar）或放到 classpath；每个插件用独立 `URLClassLoader` 加载，父加载器是网关的 AppClassLoader。避免与网关已有依赖（Netty、fastjson2、slf4j）版本冲突。
7. **异常处理**：`handle` 抛异常会向上传播导致连接异常关闭；建议在插件内 try/catch 并返回业务错误码报文。
8. **入参/返回是 HTTP DTO**：`handle(HttpRequest, HttpResponse)` 中仅 body 为 `byte[]`；网关用 `HttpServerCodec` + `HttpObjectAggregator`（上限 10MB）聚合成完整 HTTP 请求后再交给插件。

---

## 九、注册与使用（管理 API）

管理端由 **Spring Boot 内嵌 Tomcat**（Spring MVC）承载，**默认仅绑定 `127.0.0.1:9000`**（见 `application.yml` 的 `server.address` / `server.port`）。若 `gateway.admin-token`（环境变量 `GATEWAY_ADMIN_TOKEN`）非空，请求需带令牌（query 参数 `token=xxx` 或请求头 `X-Admin-Token: xxx`）。

| 方法 | 路径 | 参数 | 说明 |
|------|------|------|------|
| 保存/更新配置并启动 | `POST /update` | body: PortConfig(JSON) | 不存在则创建启动，存在则热更新 |
| 启动 | `GET /start` | `?port=8001,8002`（省略=全量启用项） | 已运行的端口走热更新 |
| 停止 | `GET /stop` | `?port=8001`（省略=全部） | 仅停止并释放 JAR，保留配置 |
| 彻底卸载 | `DELETE /port/{port}` | 路径参数 port | 停止端口 + 释放 JAR + 删除端口配置；物理 JAR 文件与转发规则保留 |
| 列表/状态 | `GET /list` | 无 | 返回各端口运行状态 |

### 注册一个插件端口

```bash
curl -X POST http://127.0.0.1:9000/update \
  -H 'Content-Type: application/json' \
  -d '{
    "port": 8001,
    "jarPath": "echo-plugin.jar",
    "className": "com.yourorg.plugin.EchoPlugin",
    "status": 1
  }'
```

若配了 token：`curl ... 'http://127.0.0.1:9000/update?token=xxx'` 或加 `-H 'X-Admin-Token: xxx'`。

### 热更新（改插件 JAR / 换实现）

替换 JAR 文件（建议改文件名带版本，如 `echo-plugin-v2.jar`）后，再次 `POST /update` 或 `GET /start?port=8001`：

```bash
curl -X POST http://127.0.0.1:9000/update \
  -H 'Content-Type: application/json' \
  -d '{"port":8001,"jarPath":"echo-plugin-v2.jar","className":"com.yourorg.plugin.EchoPlugin","status":1}'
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
| `jarPath` | String | — | 插件 JAR 路径（必填）。纯文件名/相对路径基于 `gateway.plugin-dir`（默认 `plugins/`）解析；绝对路径原样保留。统一校验 `.jar` 后缀与文件存在 |
| `className` | String | — | 插件全限定类名（必填） |
| `status` | int | 1 | 1=启用(ACTIVE)，0=停用 |

> 证书与转发配置已移至 `gw_forward_rule`（通过 `encryptCertName`/`signCertName` 绑定证书，由 `encryptMode`/`signMode` 决定加解密/加签），`PortConfig` 不再持有证书引用。

> 网关按标准 HTTP 解析请求，最大请求体 10MB（`DefaultParam.NETTY.MAX_FRAME_LENGTH`，由 `HttpObjectAggregator` 限制）。

---

## 十一、最佳实践与常见坑

**推荐做法**
- 插件保持**无状态**，`handle` 内不写共享可变字段。
- 加解密/签名对接外部服务时做好超时与重试，避免阻塞 Netty 线程；重 I/O 场景考虑内部线程池。
- 返回业务错误时用**约定的错误码报文**，而不是抛异常关连接。
- 发布新版本用**新 JAR 文件名**，便于回滚与避免文件锁。
- 上线前用小流量端口验证请求 method/path/headers 与后端 nginx 的路由配置一致。

**常见坑**
- ❌ 忘记无参构造 → 加载即失败。
- ❌ `className` 写成文件名或漏包名 → `ClassNotFoundException`。
- ❌ `decrypt` 返回 null → 连接被关闭。
- ❌ 把 Netty/fastjson 等打进插件 fat-jar 且版本不一致 → 类冲突。
- ❌ 客户端发送非标准 HTTP 报文 → `HttpServerCodec` 解析失败，连接被关闭。
- ❌ 在 `handle` 里做长耗时同步调用 → 拖垮 worker 线程，影响同端口其它连接。

---

## 十二、最小可用示例回顾

1. 写 `EchoPlugin implements TcpPlugin`，实现 `handle`，无参构造。
2. `mvn package` → `echo-plugin.jar`，放到网关插件目录（默认 `plugins/`）。
3. `POST /update` 注册端口 8001（先跑通业务）。
4. 用 HTTP 客户端发标准请求（如 `curl http://127.0.0.1:8001/...`），看到 `echo: ...` 响应。
5. 需要转发/加解密时，用 `/rule/add` 配 url 规则（含证书名与加解密模式），插件在 `handle()` 内 `ctx.matchRule(url)` 后按需 `ctx.encrypt/sign` 并 `ctx.forward(...)`。
