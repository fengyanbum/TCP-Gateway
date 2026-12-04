# plugin-api 插件开发 SDK 契约文档

> 适用版本：TCP-Gateway 1.0-SNAPSHOT（Java 11）
> 模块坐标：`com.baiym.gateway:plugin-api:1.0-SNAPSHOT`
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
| `TcpPlugin` | 插件主接口：`handle(HttpRequest, RequestContext)` + 可选 `init/sign/decrypt/encrypt/verify/resolveStatusCode/isSuccess` |
| `PluginContext` | 网关注入的**底层能力**：`matchRule(url)` 规则匹配、`forward(rule, http, payload[, strategy, timeoutMs])` HTTP 转发（method/headers 透传、path 按 targetUrl 改写、解析完整 HTTP 响应）、`resolveCertId`、按编号 `sign/decrypt/encrypt/verify` |
| `ForwardRule` | 转发规则 DTO：`receiveUrl`/`matchType`/`encryptMode`/`signMode`/`encryptCertId`/`signCertId`/`targets` 等 |
| `ForwardTarget` | 转发目标：`host`/`port` |
| `MatchType` | URL 匹配方式：`EXACT`(0) 精确 / `PREFIX`(1) 前导 |
| `ForwardResult` | 转发结果（`statusCode` 取后端 HTTP 状态码 + `headers` 后端响应头 + `body` + `target` + `elapsedMs` + `success`） |
| `ForwardStrategy` | 多目标聚合策略：`FIRST_RESPONSE` / `LAST_RESPONSE` / `FIRST_SUCCESS` / `FIRST_FAILURE` |
| `CryptoService` | 统一加解密服务接口（网关实现，插件默认方法委托它） |
| `CryptoServiceRegistry` | 全局持有器：`setInstance` / `getInstance` |

> **架构原则**：网关只提供能力（查规则、HTTP 收发、加解密、证书解析），**所有业务决策由插件在 `handle()` 内完成**——解析 url、匹配规则、决定是否加密/加签、单目标还是多目标、聚合策略与超时。旧 `server_group` 机制已废弃。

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

会把父 pom（`com.baiym.gateway:TCP-Gateway`）与 `plugin-api` 安装到本地 `~/.m2`。

### 3.2 你的插件工程 `pom.xml`

```xml
<dependencies>
    <!-- 铁律：契约接口必须 provided，禁止打进 fat-jar -->
    <dependency>
        <groupId>com.baiym.gateway</groupId>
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
                        <exclude>com.baiym.gateway:plugin-api</exclude>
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

import plugin.*;
import java.nio.charset.StandardCharsets;

public class YourPlugin implements TcpPlugin {

    private transient PluginContext ctx;

    @Override
    public void init(PluginContext ctx) { this.ctx = ctx; }

    @Override
    public HttpResponse handle(HttpRequest http, RequestContext request) throws Exception {
        // 0) 网关已解析 HTTP：method/path/headers/body；request.remoteIp 为 XFF 解析后的真实 IP
        log.info("来自 {} 的请求: {} {}", request.remoteIp, http.method, http.path);
        if ("GET".equalsIgnoreCase(http.method) && "/ping".equalsIgnoreCase(http.path)) {
            return HttpResponse.ok("PONG");
        }

        // 1) 网关按 port+url 匹配规则（精确优先，前导取最长）
        ForwardRule rule = ctx.matchRule(http.path);
        if (rule == null || rule.targets == null || rule.targets.isEmpty()) {
            return HttpResponse.status(404, "ERR_NO_ROUTE");
        }

        // 2) 插件按规则决定是否加签/加密
        byte[] out = http.body;
        if (rule.signMode == 1 && rule.signCertId > 0)    out = ctx.sign(rule.signCertId, out);
        if (rule.encryptMode == 1 && rule.encryptCertId > 0) out = ctx.encrypt(rule.encryptCertId, out);

        // 3) HTTP 转发：单目标直达 / 多目标按策略聚合
        //    网关构造完整 HTTP 请求：method/headers 透传，path 按 rule.targetUrl 改写；
        //    ForwardResult.statusCode 取后端 HTTP 状态码，r.headers 为后端响应头。
        ForwardResult r = ctx.forward(rule, http, out);

        byte[] body = r == null ? null : r.body;
        if (body == null) return HttpResponse.ok(new byte[0]);

        // 4) 对响应解签/解密
        if (rule.signMode == 2 && rule.signCertId > 0 && !ctx.verify(rule.signCertId, body)) {
            return HttpResponse.status(502, "ERR_SIGN");
        }
        if (rule.encryptMode == 2 && rule.encryptCertId > 0) body = ctx.decrypt(rule.encryptCertId, body);
        return HttpResponse.ok(body);
    }
}
```

### 3.4 打包与校验

```bash
mvn package
# 校验铁律：fat-jar 内不得含 plugin/* 或 model/*
jar tf target/your-plugin.jar | grep -E "^plugin/|^model/" && echo "FAIL 契约被打进" || echo "OK 铁律满足"
```

### 3.5 配置转发规则（管理 API）

规则通过管理 API 配置，字段（JSON）与 `ForwardRule` DTO 对应：

```bash
curl -X POST -H "Content-Type: application/json" \
  -d '{
    "port": 8080,
    "receiveUrl": "/api/data",
    "matchType": 0,
    "targetUrl": "/backend",
    "encryptMode": 0, "signMode": 0,
    "encryptCertName": "", "signCertName": "",
    "strategy": 3, "timeoutMs": 3000,
    "targets": [{"host":"127.0.0.1","port":9090},{"host":"127.0.0.1","port":9091}]
  }' http://127.0.0.1:9000/rule/add

curl http://127.0.0.1:9000/rule/list?port=8080
curl -X DELETE http://127.0.0.1:9000/rule/delete/1
```

字段说明：
- `matchType`：`0`=精确匹配、`1`=前导匹配（精确优先，前导取最长前缀）
- `encryptMode`/`signMode`：`0`=不启用、`1`=加密/加签、`2`=解密/解签
- `encryptCertName`/`signCertName`：证书名称（指向 `gw_certificate_info.cert_name`），网关解析为 certId 注入 DTO
- `strategy`：`1`=FIRST_RESPONSE `2`=LAST_RESPONSE `3`=FIRST_SUCCESS `4`=FIRST_FAILURE（仅多目标时插件可用）
- `targets`：1 个=单目标直达；多个=插件可并行扇出聚合

> 注意：枚举字段须传数字或名称（如 `matchType:0` 或 `"EXACT"`），不要传 `{"code":0}` 对象形式。

### 3.6 注册插件到网关

通过管理 API（端口 9000）的 `/update` 配置本地 `jarPath` 绑定插件 JAR，详见 `PLUGIN_GUIDE.md` 第九节。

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

- **Java SPI 自动发现厂商实现**：`CryptoDeviceClientFactory` 当前在 `AppConfig.cryptoService()` 显式注册，后续可升级为 `ServiceLoader` 自动发现。
- **远程 Maven 仓库分发**：将 `plugin-api` 发布到公司 Nexus，开发者直接 `<version>` 引用，免本地 `install`。
- **插件脚手架**：提供 `archetype` 一键生成插件工程骨架。
