# TCP-Gateway 项目说明文档

## 1. 项目概述

**TCP-Gateway** 是一个基于 **Netty 的可插拔式 TCP 网关/代理服务器**，支持动态端口管理、插件热更新、转发到后端服务器组、加解密与数字签名验签等能力，证书由网关统一托管（多厂商设备），通过 HTTP API 统一管理。

| 属性 | 值 |
|------|-----|
| **项目名称** | TCP-Gateway |
| **GroupID** | `com.baiym` |
| **Java 版本** | JDK 11 |
| **构建工具** | Maven（多模块） |
| **核心框架** | Netty 4.2.12.Final |
| **默认管理端口** | 9000 |

### 1.1 模块划分

| 模块 | ArtifactID | 说明 |
|------|-----------|------|
| 根工程 | `TCP-Gateway`（pom 聚合） | 仅做聚合，`modules=[plugin-api, gateway]` |
| `plugin-api/` | `com.baiym:plugin-api:1.0-SNAPSHOT` | **插件开发 SDK**，零第三方依赖（仅 JDK） |
| `gateway/` | `com.baiym:gateway:1.0-SNAPSHOT`（`finalName=TCP-Gateway`） | 网关核心实现，编译依赖 `plugin-api` |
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
│       │   ├── ForwardResult.java / ForwardStrategy.java
│       │   ├── ServerGroup.java / ServerNode.java
│       │   ├── CryptoService.java             # 统一加解密服务接口
│       │   └── CryptoServiceRegistry.java     # 全局持有器
│       └── model/CertificateContext.java      # 证书引用 DTO（仅 certId/类型/名称）
├── gateway/                                   # 网关核心实现
│   ├── pom.xml
│   └── src/main/java/
│       ├── core/                              # 核心（启动、生命周期、插件管理、证书服务）
│       │   ├── Bootstrap.java                 # ★ 入口类
│       │   ├── ServerManager.java             # 服务器生命周期管理
│       │   ├── PluginManager.java             # 插件加载（URLClassLoader 动态加载 JAR）
│       │   ├── PluginHolder.java              # 热更新：AtomicReference 包装插件
│       │   ├── PipelineFactory.java
│       │   ├── ServerChannelInitializer.java
│       │   ├── CryptoServiceImpl.java         # 证书托管实现（查 certId→按厂商路由设备）
│       │   ├── CryptoDeviceClientFactory.java # 多厂商路由
│       │   ├── SigningMachineClient.java / EncryptionMachineClient.java  # 设备客户端接口
│       │   └── UnsupportedSigningClient.java / UnsupportedEncryptionClient.java  # 占位实现
│       ├── api/                               # HTTP 管理接口（JDK HttpServer）
│       │   ├── AdminController.java
│       │   └── AdminHttpServer.java
│       ├── netty/                            # Netty 网络层 + handler 处理链
│       │   ├── TcpServer.java / PluginAttr.java
│       │   └── handler/  (FrameDecoder, ByteArrayEncoder, Verify/Decrypt/Business/Encrypt/Sign)
│       ├── model/                            # PortConfig / CertificateInfo / ServerInstance / ServerStatusInfo / ServerOperationLog
│       ├── repository/                       # DAO + JDBC（SQLite / Oracle）
│       └── Util/                             # 工具类
│   └── src/main/resources/sql/               # init_sqlite.sql / init_oracle.sql
└── plugin-examples/
    └── sample-plugin/                        # 插件开发示例（provided 依赖 plugin-api + shade 打 fat-jar）
```

---

## 3. 核心依赖

### 3.1 gateway 模块

| 依赖 | 版本 | 用途 |
|------|------|------|
| netty-all | 4.2.12.Final | 网络通信框架 |
| slf4j-api + logback-classic | 2.0.17 / 1.5.13 | 日志 |
| fastjson2 | 2.0.61 | JSON 序列化 |
| sqlite-jdbc | 3.46.1.0 | SQLite 驱动（默认） |
| zstd-jni (provided) | 1.5.7-6 | Zstandard 压缩 |
| com.baiym:plugin-api (compile) | 1.0-SNAPSHOT | 插件契约接口 |

### 3.2 plugin-api 模块

**零第三方依赖**（仅 JDK），可独立分发给插件开发者。

---

## 4. 数据库设计

支持 **SQLite**（嵌入式，默认）和 **Oracle**（企业级），共 **6 张表**：

| 表 | 作用 |
|----|------|
| `port_config` | 端口/协议配置（含加解密开关、证书引用、转发绑定） |
| `certificate_info` | 证书/设备连接配置（含 `vendor` 多厂商、访问设备的 `password`） |
| `server_group` | 后端服务器组定义 |
| `server_group_node` | 服务器组节点（IP/端口/权重/状态） |
| `server_status_info` | 端口运行状态 |
| `server_operation_log` | 操作审计日志 |

### 4.1 port_config 关键字段

| 字段 | 说明 |
|------|------|
| id / port / enabled / jar_path / class_name | 端口与绑定插件 |
| length_header_length | 长度头字节数（0/2/4） |
| need_decrypt / need_encrypt / need_verify / need_sign | 加解密/签名开关 |
| sign_cert_id / encrypt_cert_id | 关联 `certificate_info.id`（签名机/加密机） |
| server_group_name | 绑定的后端服务器组 |
| forward_strategy / forward_timeout_ms | 转发聚合策略 / 超时 |

> 完整字段与 snake_case 列映射见 `DATABASE.md`。

### 4.2 certificate_info 关键字段

- `cert_type ∈ {SIGN, ENCRYPT}`：区分签名机 / 加密机
- `vendor`：厂商名（如 SANSEC / WESTONE），配置时一并定义
- `server_url / username / password / cert_dn / cert_sn / ext_data`：访问该设备的连接与凭据（`password` 是访问设备用，插件不可见）
- `status`：启用 / 禁用

---

## 5. 核心架构与模块说明

### 5.1 启动流程 (`Bootstrap`)

```
Bootstrap.main()
  ├─ 创建 ConfigRepository（SQLite，自动建表）
  ├─ 构造 CryptoDeviceClientFactory → 注册厂商实现（含占位 UnsupportedXxxClient）
  ├─ 构造 CryptoServiceImpl → CryptoServiceRegistry.setInstance(...)   # 证书托管接线
  ├─ 创建 ServerManager（转发扇出线程池）
  ├─ 创建 AdminController
  ├─ 【自动恢复】从 DB 加载所有启用端口并启动
  └─ 启动 AdminHttpServer（HTTP 管理，9000）
```

### 5.2 插件系统

#### 加载与热更新
- `PluginManager` 用 **URLClassLoader**（父加载器 = 网关 classpath）动态加载外部 JAR，强制校验实现 `plugin.TcpPlugin`。
- `PluginHolder` 用 `AtomicReference<TcpPlugin>` 包装，**连接级隔离 + 热更新零停机**（旧连接用旧插件）。

#### 插件接口 (`plugin.TcpPlugin`)

```java
public interface TcpPlugin {
    byte[] handle(byte[] msg) throws Exception;                 // ★ 必须实现 - 业务处理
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
- 契约接口抽为 `plugin-api` 模块（`com.baiym:plugin-api`，零依赖）。
- 开发者 `provided` 依赖它；**插件 JAR 禁止打包 plugin-api**（否则两份 `TcpPlugin` → `instanceof` 失败）。自有依赖打 fat-jar。
- 详见 `PLUGIN_SDK.md` 与 `PLUGIN_GUIDE.md`（"如何获取插件接口"一节）。

### 5.3 转发与服务器组（v2）

- 转发**下沉到插件 `handle()` 内**，通过 `PluginContext.forward(groupName, payload, strategy, timeoutMs)` 引用后端组并扇出。
- 聚合策略 `ForwardStrategy`：首个响应 / 最后响应 / 首个成功 / 首个失败。
- 成败按状态码：传输失败 = 503；成功取插件 `resolveStatusCode`（默认非空 = 200），`isSuccess` 默认 2xx。
- `port_config` 绑定 `server_group_name`；组定义见 `server_group` / `server_group_node`。

### 5.4 证书统一管理（多厂商）

- `port_config` 只存 `sign_cert_id` / `encrypt_cert_id`（数字引用），**不含任何设备密码**。
- 插件在 `handle()` 内调用 `ctx.sign(certId, msg)` / `ctx.decrypt(certId, msg)`，或由 `TcpPlugin` 默认方法自动委托 `CryptoService`：查 `certId` → 校验 `cert_type`/`status` → 取 `info.vendor` → 从 `CryptoDeviceClientFactory` 路由到对应厂商 `SigningMachineClient` / `EncryptionMachineClient` → 自动把报文发到设备完成加解密/加验签。
- 厂商设备线协议为**扩展点**：未对接时 `UnsupportedXxxClient` 抛清晰异常；新增厂商 = 写一份实现 + 在 `Bootstrap` 注册，不改 `CryptoService` / 插件 / 管道。
- 设计详情见 `CERT_MANAGEMENT.md`。

### 5.5 Netty 处理管道 (Pipeline)

```
入站：FrameDecoder → ByteArrayDecoder → [VerifyHandler] → [DecryptHandler] → BusinessHandler
出站：BusinessHandler → [EncryptHandler] → [SignHandler] → ByteArrayEncoder
```
- `Verify/Decrypt/Encrypt/Sign` 按端口开关条件执行；`CertificateContext` 由网关按 `cert_id` 构造（仅编号，不含敏感字段）。
- `BusinessHandler` 调用 `plugin.handle()`；`handle` 内转发须 offload 到业务线程池，避免阻塞 Netty IO 线程。

---

## 6. HTTP 管理 API

使用 **JDK 内置 HttpServer**（非 Spring），监听 **9000 端口**。

| 路径 | 方法 | 说明 |
|------|------|------|
| `/start` | GET | 启动/重载指定或全部端口 |
| `/stop` | GET | 停止指定或全部端口 |
| `/update` | POST | 更新端口配置（JSON）并落库，未运行则启动、否则热更新 |
| `/list` | GET | 返回运行中端口统计（JSON） |

> 证书、服务器组等资源的增删改查亦通过管理 API / 数据库配置；契约见 `PLUGIN_GUIDE.md`、`DATABASE.md`。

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

程序将：初始化 SQLite（自动建表）→ 从 DB 恢复已启用端口 → 启动 HTTP 管理（9000）。

### 7.3 开发插件

```bash
# 1) 安装 SDK 到本地仓库（一次性）
mvn install -pl plugin-api -am -DskipTests

# 2) 你的插件工程：provided 依赖 com.baiym:plugin-api:1.0-SNAPSHOT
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
  -d '{"port":8080,"jar_path":"/path/to/plugin.jar","class_name":"com.example.MyPlugin"}'
```

---

## 8. 核心特性

| 特性 | 说明 |
|------|------|
| 多端口多协议 | 每端口独立配置，支持不同插件 JAR 与协议参数 |
| 插件化 + 独立 SDK | 外部 JAR 动态加载；契约抽为 `plugin-api` 模块，开发者 `provided` 继承 |
| 热更新 | 基于 AtomicReference，替换插件无需重启端口 |
| 转发 + 服务器组 | 插件内 `forward()` 扇出，4 种聚合策略，状态码判定成败 |
| 证书统一管理（多厂商） | 端口只存证书编号；网关按厂商路由设备完成加解密/加验签；插件不碰 password |
| 安全传输管道 | 完整加密/解密 + 签名/验签处理链 |
| 粘包/拆包 | LengthFieldBasedFrameDecoder，支持 0/2/4 字节长度头 |
| 嵌入式数据库 | 默认 SQLite 自动建表，提供 Oracle DDL |
| 崩溃恢复 | 启动自动从 DB 恢复所有已启用端口 |
| 轻量级 | 无 Spring 依赖，纯 JDK HttpServer |

---

## 9. 架构总览图

```
┌─────────────────────────────────────────────────────────────┐
│            Bootstrap (入口) → 注册 CryptoService             │
│  ┌────────────┐  ┌──────────────┐  ┌────────────────────┐  │
│  │ServerManager│  │ConfigRepository│  │AdminHttpServer:9000│  │
│  └─────┬──────┘  └──────┬───────┘  └─────────┬──────────┘  │
│  ┌─────▼──────┐  ┌──────▼───────┐  ┌─────────▼──────────┐  │
│  │PluginManager│  │  PortConfigDao│  │  AdminController   │  │
│  │(动态加载JAR)│  │ (CRUD配置)    │  │  (API 业务逻辑)     │  │
│  └─────┬──────┘  └──────────────┘  └────────────────────┘  │
│  ┌─────▼──────┐                                            │
│  │PluginHolder│ ←── AtomicReference (热更新)                │
│  └─────┬──────┘                                            │
│  ┌─────▼──────────────────────────────────────────────┐    │
│  │  TcpServer (Netty) → Pipeline:                     │    │
│  │  FrameDec→[Verify]→[Decrypt]→Business→[Encrypt]→[Sign]→Enc│
│  │                              ↓                         │    │
│  │                   TcpPlugin.handle()                  │    │
│  │                       ├─ ctx.forward(组,策略)          │    │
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
| `CHANGELOG.md` | 转发功能重构 v1 → v2 变更概述 |
