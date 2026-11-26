# 变更概述：转发功能重构 v1 → v2

> 日期：2026-07-21
> 关联文档：`FEATURE_FORWARDING.md`（完整规格）、`PLUGIN_GUIDE.md`（插件开发规范）

## 一、为什么要改

v1 设计把"转发扇出 + 多目标聚合"放在网关 `BusinessHandler` 管道里实现，存在两个问题：
1. 成败只能按**传输层**（连上 + 非空响应）判定，无法表达 HTTP 风格的业务状态码（200/404/503…）。
2. 目标地址写在端口配置里，无法复用一组后端给多个端口，也无法在插件内按报文类型灵活选择目标。

v2 改为：**转发下沉到插件内部**，网关只暴露转发能力，成败按**状态码**判定，后端目标以**服务器组**形式独立管理、按名称被端口和插件引用。

## 二、架构变化

| 维度 | v1 | v2 |
|------|----|----|
| 转发实现位置 | 网关管道（BusinessHandler） | 插件 `handle()` 内调 `ctx.forward(...)` |
| 成败判定 | 传输层（连上+非空=成功） | **状态码**（传输失败=503；成功取 `resolveStatusCode` 默认非空=200；`isSuccess` 默认 2xx） |
| 目标配置 | `port_config.forward_targets` JSON | **独立服务器组**（`server_group` + `server_group_node`），端口绑定 `server_group_name` |
| 固定格式返回 | 无 | `handle()` 内直接 `return` 固定字节，与转发分发互斥独立 |
| 策略语义 | 传输层 SUCCESS/FAIL | 状态码 SUCCESS/FAIL |

## 三、接口变更（已落地）

`plugin/TcpPlugin.java` 新增 3 个 `default` 方法（**不破坏现有插件**）：
- `void init(PluginContext ctx)` — 网关注入转发/服务器组上下文
- `int resolveStatusCode(byte[] body)` — 响应体 → 状态码（默认非空=200）
- `boolean isSuccess(int statusCode)` — 状态码 → 成败（默认 2xx）

新增类型（同 `plugin/` 包）：
- `PluginContext` — 转发能力：`forward(组名, payload, 策略, 超时)` / `getGroup(名)`
- `ForwardResult` — `{statusCode, body, target, elapsedMs, success}`
- `ForwardStrategy` — 4 枚举：`FIRST_RESPONSE` / `LAST_RESPONSE` / `FIRST_SUCCESS` / `FIRST_FAILURE`
- `ServerGroup` / `ServerNode` — 后端组与节点模型

## 四、配置与 DB 变更

**PortConfig / `port_config` 表**
- 新增：`serverGroupName`、`forwardStrategy`（默认 1）、`forwardTimeoutMs`（默认 3000）
- 移除 v1 规划的：`forwardEnabled` / `forwardTargets` / `forwardErrorResponse`

**新增两张表**
- `server_group(id, name UK, description, default_timeout_ms, create_time, update_time)`
- `server_group_node(id, group_id, host, port, timeout_ms, weight, seq)`

## 五、HTTP API 变更

- 端口服务：`/update` `/start` `/list` 支持 `serverGroupName` / `forwardStrategy` / `forwardTimeoutMs`；`validate` 校验组存在且至少 1 节点。
- 服务器组管理（新增）：`/group/add` `/group/update` `/group/delete` `/group/list`。

## 六、影响文件清单

| 文件 | 状态 |
|------|------|
| `plugin/TcpPlugin.java` | 已改（新增 3 default 方法） |
| `plugin/PluginContext.java` `ForwardResult.java` `ForwardStrategy.java` `ServerGroup.java` `ServerNode.java` | 已新增 |
| `model/PortConfig.java` | 待改（加 3 字段） |
| `core/PluginManager.java` | 待改（加载/热更新后 `plugin.init(ctx)`） |
| `core/PluginContextImpl.java` `core/ServerGroupRepository.java` + DAO | 待新增 |
| `netty/BusinessHandler.java` | 待改（`handle()` offload 到业务线程池） |
| `core/ServerChannelInitializer.java` | 待改（注入 `PluginContext`） |
| `api/AdminController.java` | 待改（端口 validate + `/group/*`） |
| `resources/sql/init_sqlite.sql` `init_oracle.sql` | 待改（新列 + 两表） |

## 七、待确认

1. 后端是 HTTP 还是 raw TCP（影响状态码解析可用性）？
2. 固定格式返回与转发是否需要并发（先回 ack 再后台转发）？本期按互斥分支。
3. 成功段是否需可配（如 200~399）？
4. 节点权重是否生效（本期预留未用）？
5. 被引用服务器组删除时的行为（本期拒绝删除）？

## 八、实现约束提醒

- `JdbcUtil.executeInsert/executeUpdate` 直接以 Java 字段名当列名，与 snake_case 列不一致；新增列/表写入路径务必在 DAO `colMap` 用 snake_case，或统一修复 `JdbcUtil` 命名映射（读取路径 `ListQueryByDataBean` 已修 `snakeToCamel`）。
- `handle()` 必须运行在业务线程池，不能在 Netty IO 线程上调用阻塞式 `ctx.forward`，否则卡死 IO 线程。
