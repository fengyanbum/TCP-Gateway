# 变更概述

> 日期：2026-12-03
> 说明：本文记录当前已落地的关键架构状态。历史规划中未落地的“服务器组”机制已废弃。

## 一、当前架构

- 网关为标准 HTTP 服务器：pipeline = `HttpServerCodec` + `HttpObjectAggregator`（10MB）+ `HttpServerHandler`。
- 插件契约：`TcpPlugin.handle(HttpRequest, RequestContext)`，由 `BIZ_POOL` 业务线程池执行，避免阻塞 Netty IO 线程。
- 转发下沉到插件：插件通过 `ctx.matchRule(path)` 命中规则后调用 `ctx.forward(rule, http, payload[, strategy, timeoutMs])`。
- 网关统一构造完整 HTTP 请求：method/headers 透传，path 按 `rule.targetUrl` 替换 `receiveUrl` 前缀改写，body 为插件处理后的 payload；解析后端完整 HTTP 响应（status / headers / body，兼容 chunked）。
- `ForwardResult.statusCode` 取后端 HTTP 状态码（仅状态行解析失败时降级用 `resolveStatusCode`）；`ForwardResult.headers` 携带后端响应头。
- 多目标聚合策略 `ForwardStrategy`：首个响应 / 最后响应 / 首个成功 / 首个失败；成败由 `TcpPlugin.isSuccess()` 判定（默认 2xx）。
- 无长度头拆包、无裸 TCP 转发、无服务器组概念。

## 二、数据模型

- 共 6 张表：`gw_port_config`、`gw_certificate_info`、`gw_server_status_info`、`gw_server_operation_log`、`gw_forward_rule`、`gw_forward_rule_target`。
- 端口表只保留基础配置与插件绑定；转发规则（URL、策略、超时、加解密开关与证书名）在 `gw_forward_rule`；目标在 `gw_forward_rule_target`。
- 证书按名称绑定在规则上，由网关解析为 certId 供插件调用托管加解密。

## 三、数据库初始化

- 启动程序**不再**自动执行 `init_sqlite.sql`；部署前需手动初始化。
- 原 `init_oracle.sql` 已改为 `init_dm8.sql`（达梦 DM8），`gateway/pom.xml` 增加 `com.dameng:DmJdbcDriver18:8.1.3.140`。
- 默认数据源仍为 SQLite，可通过 `application.yml` 的 `spring.datasource` 切换。

## 四、心跳处理

- `uri` 为空或 `/`、无请求头、无请求体，任一命中即视为心跳：返回空 200，不调用插件、不记录日志。

## 五、管理 API

- Spring Boot 内置 Undertow（2.2.41.Final）承载管理 API，`127.0.0.1:9000`；token 由环境变量 `GATEWAY_ADMIN_TOKEN` 注入。
- 路由：`/start`、`/stop`、`/update`、`/list`、`/rule/add`、`/rule/update`、`/rule/delete/{id}`、`/rule/list`。

## 六、已废弃的历史方案

- `server_group` / `server_group_node` 表与 `ServerGroup` / `ServerNode` 模型：未落地，已由 `gw_forward_rule_target` 取代。
- `BusinessHandler`、四个密码学 pipeline handler、`need_*` 开关、`length_header_length` 配置：均已移除。
- `forward(组名, payload, 策略, 超时)` 接口：已删除。
- `Util.JdbcUtil` 与反射列映射：已删除，DAO 统一使用 `JdbcTemplate` + 显式 `RowMapper`。
