# TCP-Gateway 项目说明文档

## 1. 项目概述

**TCP-Gateway** 是一个基于 **Netty 的可插拔式 HTTP 网关**，按 URL 规则转发到后端 HTTP 服务，支持动态端口管理、插件热更新、多目标聚合、按规则加解密与数字签名验签等能力，证书由网关统一托管（多厂商设备），通过 HTTP API 统一管理。

| 属性 | 值 |
|------|-----|
| **项目名称** | TCP-Gateway |
| **GroupID** | `com.baiym.gateway` |
| **Java 版本** | JDK 11 |
| **构建工具** | Maven（多模块） |
| **核心框架** | Netty 4.2.12.Final |
| **默认管理端口** | 9000 |

### 1.1 模块划分

| 模块 | ArtifactID | 说明 |
|------|-----------|------|
| 根工程 | `TCP-Gateway`（pom 聚合） | 仅做聚合，`modules=[plugin-api, gateway]` |
| `plugin-api/` | `com.baiym.gateway:plugin-api:1.0-SNAPSHOT` | **插件开发 SDK**，零第三方依赖（仅 JDK） |
| `gateway/` | `com.baiym.gateway:gateway:1.0-SNAPSHOT`（`finalName=TCP-Gateway`） | 网关核心实现，编译依赖 `plugin-api` |
| `plugin-examples/sample-plugin/` | `com.baiym.example:sample-plugin` | 第三方插件开发示例（**独立工程，非网关 reactor**） |

---

## 2. 项目结构

```
TCP-Gateway/
├── pom.xml                                    # 聚合 pom（packaging=pom）
├── plugin-api/                                # 插件开发 SDK（独立模块）
│   ├── pom.xml
│   └── src/main/java/
│       ├── plugin/                            # 契约接口（开发者面向）
│       │   ├── TcpPlugin.java                 # ★ 插件主接口
│       │   ├── PluginContext.java             # 网关注入的能力（转发/按编号加解密）
│       │   ├── HttpRequest.java / HttpResponse.java / RequestContext.java
│       │   ├── ForwardRule.java / ForwardTarget.java / ForwardResult.java / ForwardStrategy.java / MatchType.java
│       │   ├── CryptoService.java             # 统一加解密服务接口
│       │   └── CryptoServiceRegistry.java     # 全局持有器
│       └── model/CertificateContext.java      # 证书引用 DTO（仅 certId/类型/名称）
├── gateway/                                   # 网关核心实现
│   ├── pom.xml
│   └── src/main/java/
│       ├── core/                              # 核心（启动、生命周期、插件管理、证书服务）
│       │   ├── Bootstrap.java                 # 兼容启动入口（委托 Spring Boot）
│       │   ├── ServerManager.java             # 服务器生命周期管理
│       │   ├── PluginManager.java             # 插件加载（URLClassLoader 动态加载 JAR）
│       │   ├── PluginHolder.java              # 热更新：AtomicReference 包装插件
│       │   ├── PipelineFactory.java
│       │   ├── ServerChannelInitializer.java
│       │   ├── CryptoServiceImpl.java         # 证书托管实现（查 certId→按厂商路由设备）
│       │   ├── CryptoDeviceClientFactory.java # 多厂商路由
│       │   ├── SigningMachineClient.java / EncryptionMachineClient.java  # 设备客户端接口
│       │   └── UnsupportedSigningClient.java / UnsupportedEncryptionClient.java  # 占位实现
│       ├── api/                               # HTTP 管理接口（Spring MVC 控制器）
│       │   └── AdminApiController.java
│       ├── app/                               # Spring Boot 装配（AppConfig / GatewayProperties / GatewayApplication）
│       ├── netty/                            # Netty 网络层 + handler 处理链
│       │   ├── TcpServer.java / PluginAttr.java
│       │   └── handler/  (HttpServerHandler)
│       ├── model/                            # PortConfig / CertificateInfo / ServerInstance / ServerStatusInfo / ServerOperationLog
│       ├── repository/                       # DAO + JDBC（SQLite / 达梦 DM8）
│       └── Util/                             # 工具类
│   └── src/main/resources/sql/               # init_sqlite.sql / init_dm8.sql
└── plugin-examples/
    └── sample-plugin/                        # 插件开发示例（provided 依赖 plugin-api + shade 打 fat-jar）
```

---

## 3. 核心依赖

### 3.1 gateway 模块

| 依赖 | 版本 | 用途 |
|------|------|------|
| netty-all | 4.2.12.Final | 网络通信框架 |
| slf4j-api + logback-classic | 由 Spring Boot 2.7.18 BOM 统一管理 | 日志 |
| fastjson2 | 2.0.61 | JSON 序列化 |
| sqlite-jdbc | 3.46.1.0 | SQLite 驱动（默认） |
| DmJdbcDriver18 | 8.1.3.140 | 达梦 DM8 驱动（可选后端） |
| com.baiym.gateway:plugin-api (compile) | 1.0-SNAPSHOT | 插件契约接口 |

### 3.2 plugin-api 模块

**零第三方依赖**（仅 JDK），可独立分发给插件开发者。

---

## 4. 数据库设计

支持 **SQLite**（嵌入式，默认）和 **达梦 DM8**（企业级，可选），共 **6 张表**。启动程序不自动建表，需先手动执行 `init_sqlite.sql` 或 `init_dm8.sql`：

| 表 | 作用 |
|----|------|
| `gw_port_config` | 端口与插件绑定配置 |
| `gw_certificate_info` | 证书/设备连接配置（含 `vendor` 多厂商、访问设备的 `password`） |
| `gw_forward_rule` | URL 转发规则（匹配方式、目标 URL、加解密开关与证书名、策略、超时） |
| `gw_forward_rule_target` | 规则目标（IP / 端口 / 顺序 / 权重） |
| `gw_server_status_info` | 端口运行状态 |
| `gw_server_operation_log` | 操作审计日志 |

### 4.1 gw_port_config 关键字段

| 字段 | 说明 |
|------|------|
| id / port / jar_path / class_name | 端口与绑定插件（jar_path 可为文件名/相对路径/绝对路径） |
| status | 启用状态（1启用/0停用） |

> 转发规则（url、策略、超时、证书）已移至 `gw_forward_rule` / `gw_forward_rule_target`，详见 `DATABASE.md`。

> 完整字段与 snake_case 列映射见 `DATABASE.md`。

### 4.2 gw_certificate_info 关键字段

- `cert_type ∈ {SIGN, ENCRYPT}`：区分签名机 / 加密机
- `vendor`：厂商名（如 SANSEC / WESTONE），配置时一并定义
- `server_url / username / password / cert_dn / cert_sn / ext_data`：访问该设备的连接与凭据（`password` 是访问设备用，插件不可见）
- `status`：启用 / 禁用

---

## 5. 核心架构与模块说明

### 5.1 启动流程

```
Spring Boot 启动（GatewayApplication）
  ├─ AppConfig 装配 DataSource / JdbcTemplate / ConfigRepository（不自动建表）
  ├─ 构造 CryptoDeviceClientFactory → 注册厂商实现（含占位 UnsupportedXxxClient）
  ├─ 构造 CryptoServiceImpl → CryptoServiceRegistry.setInstance(...)   # 证书托管接线
  ├─ 创建 ServerManager（转发扇出线程池）
  ├─ 【自动恢复】从 DB 加载所有启用端口并启动
  └─ 内嵌 Undertow 承载管理 API（127.0.0.1:9000）
```

> 数据库表需提前手动初始化：SQLite 执行 `init_sqlite.sql`，DM8 执行 `init_dm8.sql`。

### 5.2 插件系统

#### 加载与热更新
- `PluginManager` 用 **URLClassLoader**（父加载器 = 网关 classpath）动态加载外部 JAR，强制校验实现 `plugin.TcpPlugin`。
- `PluginHolder` 用 `AtomicReference<TcpPlugin>` 包装，**连接级隔离 + 热更新零停机**（旧连接用旧插件）。

#### 插件接口 (`plugin.TcpPlugin`)

```java
public interface TcpPlugin {
    HttpResponse handle(HttpRequest http, RequestContext request) throws Exception; // ★ 必须实现 - HTTP 业务处理（含真实IP）
    default void init(PluginContext ctx) {}                      // 网关注入转发/证书上下文
    default boolean verify(byte[] msg, CertificateContext c);   // 验签（默认走网关托管 CryptoService）
    default byte[] sign(byte[] msg, CertificateContext c);       // 签名（默认托管）
    default byte[] decrypt(byte[] msg, CertificateContext c);    // 解密（默认托管）
    default byte[] encrypt(byte[] msg, CertificateContext c);    // 加密（默认托管）
    default int resolveStatusCode(byte[] body);                 // 状态码（默认 非空=200）
    default boolean isSuccess(int statusCode);                  // 成败判定（默认 2xx 成功）
}
```

> 标准插件**不写一行加解密**即获得托管能力；个性化在 `sign/decrypt/...` 自行覆写（参数 `CertificateContext` 仅含编号，无 password）。

#### 插件 SDK（独立模块）
- 契约接口抽为 `plugin-api` 模块（`com.baiym.gateway:plugin-api`，零依赖）。
- 开发者 `provided` 依赖它；**插件 JAR 禁止打包 plugin-api**（否则两份 `TcpPlugin` → `instanceof` 失败）。自有依赖打 fat-jar。
- 详见 `PLUGIN_SDK.md` 与 `PLUGIN_GUIDE.md`（"如何获取插件接口"一节）。

### 5.3 HTTP 转发

- 转发**下沉到插件 `handle()` 内**：`ctx.matchRule(path)` 命中规则后调用 `ctx.forward(rule, http, payload[, strategy, timeoutMs])`。
- 网关统一构造完整 HTTP 请求：method/headers 透传，path 按 `rule.targetUrl` 替换 `receiveUrl` 前缀改写，body 用插件处理后的 payload；后端可继续由 nginx 转发。
- 网关解析后端完整 HTTP 响应：`ForwardResult.statusCode` 取 HTTP 状态码（状态行解析失败时降级用 `resolveStatusCode`），`headers` 携带后端响应头。
- 聚合策略 `ForwardStrategy`：首个响应 / 最后响应 / 首个成功 / 首个失败；成败按 `isSuccess`（默认 2xx）。
- 目标定义在 `gw_forward_rule_target(rule_id, host, port, seq, weight)`，无服务器组概念。

### 5.4 证书统一管理（多厂商）

- 证书按 url 规则绑定在 `gw_forward_rule`（`encryptCertName`/`signCertName` → `gw_certificate_info.cert_name`），网关解析为 certId 注入 `ForwardRule`；**不含任何设备密码**。
- 插件在 `handle()` 内调用 `ctx.sign(certId, msg)` / `ctx.decrypt(certId, msg)`，或由 `TcpPlugin` 默认方法自动委托 `CryptoService`：查 `certId` → 校验 `cert_type`/`status` → 取 `info.vendor` → 从 `CryptoDeviceClientFactory` 路由到对应厂商 `SigningMachineClient` / `EncryptionMachineClient` → 自动把报文发到设备完成加解密/加验签。
- 厂商设备线协议为**扩展点**：未对接时 `UnsupportedXxxClient` 抛清晰异常；新增厂商 = 写一份实现 + 在 `AppConfig.cryptoService()` 注册，不改 `CryptoService` / 插件 / 管道。
- 设计详情见 `CERT_MANAGEMENT.md`。

### 5.5 Netty 处理管道 (Pipeline)

```
入站：HttpServerCodec → HttpObjectAggregator → HttpServerHandler → plugin.handle(HttpRequest, RequestContext)
出站：plugin 返回 HttpResponse → HttpServerHandler 转 FullHttpResponse → HttpServerCodec
```
- 网关为标准 HTTP 服务器；加解密/加验签由插件在 `handle()` 内按 `forward_rule` 决定，pipeline 不介入。
- `HttpServerHandler` 把请求 offload 到业务线程池，避免阻塞 Netty IO 线程；真实 IP 按 XFF > X-Real-IP > 直连解析。
- PROXY protocol（四层 nginx）本次不处理，后续单独讨论。

---

## 6. HTTP 管理 API

由 **Spring Boot 内置 Undertow 2.2.41.Final**（Spring MVC）承载，监听 **127.0.0.1:9000**（见 `application.yml` 的 `server.address` / `server.port`）；token 由 `gateway.admin-token`（环境变量 `GATEWAY_ADMIN_TOKEN`）配置。

> **生产环境禁用 Tomcat**：容器已由 Tomcat 切换为 Undertow（排除 `spring-boot-starter-tomcat`，并通过 `dependencyManagement` 将 Undertow 仲裁到 2.2.41.Final）。同时排除 `tomcat-embed-el`（Boot 2.7 的 starter 会传递引入它作为 EL 实现），改用 `org.glassfish:javax.el:3.0.1-b12`，因此 fat-jar 内**不含任何 `org.apache.tomcat` 组件**。Spring MVC 代码（`@RestController` / `HandlerInterceptor` / `WebMvcConfigurer`）零改动，因 Undertow 同样实现 `javax.servlet` 4.0 契约。

| 路径 | 方法 | 说明 |
|------|------|------|
| `/start` | GET | 启动/重载指定或全部端口 |
| `/stop` | GET | 停止指定或全部端口（保留配置） |
| `/update` | POST | 更新端口配置（JSON）并落库，未运行则启动、否则热更新 |
| `/port/{port}` | DELETE | 彻底卸载：停止端口、释放 JAR、删除端口配置（物理 JAR 与规则保留） |
| `/list` | GET | 返回运行中端口统计（JSON） |
| `/rule/add` `/rule/update` | POST | 新增/更新转发规则 |
| `/rule/delete/{id}` | DELETE | 删除转发规则 |
| `/rule/list` | GET | 查询转发规则 |

> 证书与转发规则可通过管理 API / 数据库配置；契约见 `PLUGIN_GUIDE.md`、`DATABASE.md`。

### 响应格式

```json
{ "code": 0, "msg": "success" }
```

---

## 7. 快速开始

### 7.1 编译构建

```bash
# 根目录：聚合构建 plugin-api + gateway
mvn clean package
```

### 7.2 运行

```bash
java -jar gateway/target/TCP-Gateway.jar
```

程序将：连接已初始化的数据库（**不会自动建表**）→ 从 DB 恢复已启用端口 → 启动 HTTP 管理（9000）。运行前请先执行 `init_sqlite.sql`（或切到 DM8 时执行 `init_dm8.sql`）。

### 7.3 开发插件

```bash
# 1) 安装 SDK 到本地仓库（一次性）
mvn install -pl plugin-api -am -DskipTests

# 2) 你的插件工程：provided 依赖 com.baiym.gateway:plugin-api:1.0-SNAPSHOT
# 3) 实现 plugin.TcpPlugin，shade 打 fat-jar（不得包含 plugin-api）
# 4) 通过管理 API 注册 JAR 并绑定端口
```

完整示例见 `plugin-examples/sample-plugin/` 与 `PLUGIN_SDK.md`。

### 7.4 通过 API 管理端口

```bash
curl http://localhost:9000/start?port=8080
curl http://localhost:9000/list
curl http://localhost:9000/stop?port=8080
curl -X POST http://localhost:9000/update -H "Content-Type: application/json" \
  -d '{"port":8080,"jarPath":"my-plugin.jar","className":"com.example.MyPlugin"}'
```

---

## 8. 核心特性

| 特性 | 说明 |
|------|------|
| 多端口 HTTP | 每端口独立配置，支持不同插件 JAR |
| 插件化 + 独立 SDK | 外部 JAR 动态加载；契约抽为 `plugin-api` 模块，开发者 `provided` 继承 |
| 热更新 | 基于 AtomicReference，替换插件无需重启端口 |
| URL 规则转发 + 多目标聚合 | 插件内 `forward()` 构造完整 HTTP 请求并扇出，4 种聚合策略 |
| 证书统一管理（多厂商） | 规则按证书名引用，网关解析为 certId 并按厂商路由设备；插件不碰 password |
| 加解密/验签 | 由插件在 `handle()` 内按 `signMode`/`encryptMode` 调 `ctx.sign/encrypt/verify/decrypt`，pipeline 不介入 |
| HTTP 编解码 | HttpServerCodec + HttpObjectAggregator，聚合完整 HTTP 请求（上限 10MB） |
| 数据库 | SQLite（默认）/ 达梦 DM8（可选）；均需手动执行初始化脚本 |
| 崩溃恢复 | 启动自动从 DB 恢复所有已启用端口 |
| 框架 | Spring Boot 2.7.18（内置 Undertow 2.2.41 承载管理 API，已彻底移除 Tomcat）+ Netty |

---

## 9. 架构总览图

```
┌─────────────────────────────────────────────────────────────┐
│       Spring Boot 启动 → AppConfig 注册 CryptoService       │
│  ┌────────────┐  ┌──────────────┐  ┌────────────────────┐  │
│  │ServerManager│  │ConfigRepository│  │Undertow:9000 API   │  │
│  └─────┬──────┘  └──────┬───────┘  └─────────┬──────────┘  │
│  ┌─────▼──────┐  ┌──────▼───────┐  ┌─────────▼──────────┐  │
│  │PluginManager│  │  PortConfigDao│  │AdminApiController  │  │
│  │(动态加载JAR)│  │ (CRUD配置)    │  │  (API 业务逻辑)     │  │
│  └─────┬──────┘  └──────────────┘  └────────────────────┘  │
│  ┌─────▼──────┐                                            │
│  │PluginHolder│ ←── AtomicReference (热更新)                │
│  └─────┬──────┘                                            │
│  ┌─────▼──────────────────────────────────────────────┐    │
│  │  TcpServer (Netty) → Pipeline:                     │    │
│  │  HttpServerCodec → HttpObjectAggregator → HttpServerHandler │
│  │                              ↓                         │    │
│  │                   TcpPlugin.handle()                  │    │
│  │                       ├─ ctx.forward(rule,http,payload) │  │
│  │                       └─ ctx.sign/decrypt(certId,..)  │    │
│  └─────────────────────────────────────────────────────┘    │
│  CryptoService → CryptoDeviceClientFactory → 厂商设备客户端   │
└─────────────────────────────────────────────────────────────┘
```

---

## 10. 文档索引

| 文档 | 内容 |
|------|------|
| `PROJECT_DOC.md` | 本文件：项目概述、结构、架构、快速开始 |
| `PLUGIN_GUIDE.md` | 插件开发与使用规范（接口契约、消息链路、证书托管、约束） |
| `PLUGIN_SDK.md` | plugin-api 契约文档（坐标、工作流、铁律、类同一性证明） |
| `DATABASE.md` | 数据库结构（6 张表、字段、snake_case 映射坑） |
| `CERT_MANAGEMENT.md` | 证书统一管理设计（多厂商路由、CryptoService） |
| `CHANGELOG.md` | 当前架构状态与已废弃的历史方案说明 |
