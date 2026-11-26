# plugin-api 插件开发 SDK 契约文档

> 适用版本：TCP-Gateway 1.0-SNAPSHOT（Java 11）
> 模块坐标：`com.baiym:plugin-api:1.0-SNAPSHOT`
> 配套示例：`plugin-examples/sample-plugin/`

---

## 1. 为什么独立成模块

网关（`gateway` 模块）在运行时通过 `URLClassLoader` 动态加载外部插件 JAR，且**父加载器 = 网关自身 classpath**。因此只要插件在编译期看到的那份 `plugin.TcpPlugin` 与运行时网关 classpath 上的 `plugin.TcpPlugin` 是**同一个类**，就能通过 `instanceof`、享受热更新。

把契约接口抽成独立、零依赖的 `plugin-api` 模块后：

- 插件开发者只需 `provided` 依赖 `plugin-api`，拿到的就是与网关一致的接口。
- 插件 JAR 不打包 `plugin-api`（铁律），运行时复用网关那份类 → 类同一性天然成立。
- 接口变更时，发新版 `plugin-api`，旧插件按语义兼容规则重编译即可。

---

## 2. 模块包含的内容（契约面）

**`plugin` 包（接口，开发者面向）**

| 类 | 作用 |
|---|---|
| `TcpPlugin` | 插件主接口：`handle(byte[])` + 可选 `init/sign/decrypt/encrypt/verify/resolveStatusCode/isSuccess` |
| `PluginContext` | 网关注入的能力：`forward(...)` 转发、`getGroup(...)`、按编号 `sign/decrypt/encrypt/verify` |
| `ForwardResult` | 转发聚合结果（`body` + `statusCode`） |
| `ForwardStrategy` | 4 种聚合策略：`FIRST_RESPONSE` / `LAST_RESPONSE` / `FIRST_SUCCESS` / `FIRST_FAILURE` |
| `ServerGroup` / `ServerNode` | 服务器组 / 节点定义 |
| `CryptoService` | 统一加解密服务接口（网关实现，插件默认方法委托它） |
| `CryptoServiceRegistry` | 全局持有器：`setInstance` / `getInstance` |

**`model` 包**

| 类 | 作用 |
|---|---|
| `CertificateContext` | 证书引用 DTO：`certId` / `certType` / `certName`（**不含 password/serverURL 等敏感字段**） |

> `plugin-api` 零第三方依赖（不碰 Netty / fastjson / slf4j），可安全独立分发。

---

## 3. 开发者工作流

### 3.1 安装 SDK 到本地仓库（一次性）

在网关工程根目录执行：

```bash
mvn install -pl plugin-api -am -DskipTests
```

会把父 pom（`com.baiym:TCP-Gateway`）与 `plugin-api` 安装到本地 `~/.m2`。

### 3.2 你的插件工程 `pom.xml`

```xml
<dependencies>
    <!-- 铁律：契约接口必须 provided，禁止打进 fat-jar -->
    <dependency>
        <groupId>com.baiym</groupId>
        <artifactId>plugin-api</artifactId>
        <version>1.0-SNAPSHOT</version>
        <scope>provided</scope>
    </dependency>

    <!-- 插件自有依赖用 compile，会被 shade 打进 fat-jar -->
    <!-- <dependency> ... </dependency> -->
</dependencies>

<build>
    <finalName>your-plugin</finalName>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-shade-plugin</artifactId>
            <version>3.5.3</version>
            <executions>
                <execution>
                    <phase>package</phase>
                    <goals><goal>shade</goal></goals>
                </execution>
            </executions>
            <configuration>
                <artifactSet>
                    <excludes>
                        <exclude>com.baiym:plugin-api</exclude>
                    </excludes>
                </artifactSet>
            </configuration>
        </plugin>
    </plugins>
</build>
```

### 3.3 实现插件

```java
package com.yourco;

import plugin.TcpPlugin;
import plugin.PluginContext;
import plugin.ForwardStrategy;
import plugin.ForwardResult;

public class YourPlugin implements TcpPlugin {

    private transient PluginContext ctx;

    @Override
    public void init(PluginContext ctx) { this.ctx = ctx; }

    @Override
    public byte[] handle(byte[] msg) throws Exception {
        // 1) 固定格式返回（如心跳应答），不转发
        // 2) 下发：ctx.forward("组名", msg, ForwardStrategy.FIRST_SUCCESS, 3000)
        ForwardResult r = ctx.forward("default", msg, ForwardStrategy.FIRST_SUCCESS, 3000);
        return (r != null && r.body != null) ? r.body : new byte[0];
    }

    // 个性化加解密：整方法覆写即可，参数 CertificateContext 仅含编号，无 password
    // @Override public byte[] sign(byte[] m, model.CertificateContext c) { ... }
}
```

### 3.4 打包与校验

```bash
mvn package
# 校验铁律：fat-jar 内不得含 plugin/* 或 model/*
jar tf target/your-plugin.jar | grep -E "^plugin/|^model/" && echo "FAIL 契约被打进" || echo "OK 铁律满足"
```

### 3.5 注册到网关

通过管理 API（端口 9000）上传 JAR 并绑定端口，详见 `PLUGIN_GUIDE.md` 第九节。

---

## 4. 铁律（违反会导致加载失败）

1. **不得把 `plugin-api` 打进插件 JAR**（`provided`）。否则两份 `TcpPlugin` → `instanceof` 失败 → "插件未实现 TcpPlugin"。
2. **自有第三方依赖必须打进 fat-jar**，否则运行时 `ClassNotFound`。
3. **不得改包名**（`plugin.*` / `model.CertificateContext` 必须原样），改了即非网关那份类。
4. **接口签名变更需同步重编译所有插件**；新增 `default` 方法不破坏旧插件。

---

## 5. 运行时类同一性证明（已验证）

网关用 `URLClassLoader(jarUrls, gatewayClassLoader)` 加载插件，父加载器含 `plugin-api` 类。已在 `sample-plugin` 验证：

```
DemoPlugin 加载器 = java.net.URLClassLoader@...
instanceof plugin.TcpPlugin = true
handle(PING) = PONG
OK  SDK 运行时契约验证通过
```

即：插件从子加载器加载，但 `plugin.TcpPlugin` 解析到父加载器的同一份类，`instanceof` 通过。

---

## 6. 后续可选增强

- **Java SPI 自动发现厂商实现**：`CryptoDeviceClientFactory` 当前在 `Bootstrap` 显式注册，后续可升级为 `ServiceLoader` 自动发现。
- **远程 Maven 仓库分发**：将 `plugin-api` 发布到公司 Nexus，开发者直接 `<version>` 引用，免本地 `install`。
- **插件脚手架**：提供 `archetype` 一键生成插件工程骨架。
