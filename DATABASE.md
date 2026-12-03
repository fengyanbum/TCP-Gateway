# TCP-Gateway 数据库结构说明

> 适用版本：Java 11 / Spring Boot 2.7.18
> 默认存储：**SQLite**（需手动执行初始化脚本建表）
> 可选后端：**达梦 DM8**（提供 `init_dm8.sql` + 列注释，驱动 `com.dameng:DmJdbcDriver18:8.1.3.140`）
> 初始化脚本：`gateway/src/main/resources/sql/init_sqlite.sql`、`init_dm8.sql`
> 程序启动**不会**自动执行任何建表脚本，部署前必须按所选后端手动初始化。

---

## 一、总体说明

网关通过 JDBC 持久化配置与运行态数据，当前代码共 **6 张表**：

| 表名 | 用途 | 是否核心 |
|------|------|----------|
| `gw_port_config` | 端口 / 插件绑定配置（网关启动与崩溃恢复的数据源） | ✅ 核心 |
| `gw_forward_rule` | **转发规则表**：port + receive_url 定位一条规则，nginx 风格匹配（精确优先、前导取最长） | ✅ 核心 |
| `gw_forward_rule_target` | 转发规则的目标表：一条规则可对应 1~N 个目标 server | ✅ 核心 |
| `gw_certificate_info` | 证书信息库（签名/加密服务器连接参数，可被复用；不区分加解密用途） | 辅助 |
| `gw_server_status_info` | 各端口运行时状态快照 | 辅助 |
| `gw_server_operation_log` | 管理操作审计日志 | 辅助 |

- **SQLite**：需手动执行 `init_sqlite.sql` 建表（`SqliteConfigRepository` 仅做 JDBC 访问，不再自动建表）；db 路径取自 `application.yml` 的 `gateway.db-path`（缺省 `data/tcp_gateway.db`），可用命令行 `--gateway.db-path=xxx` 覆盖。
- **DM8**：列名与 SQLite 一致（snake_case），区别在类型与自增实现（DM8 用 `BIGINT IDENTITY(1, 1)`）；`init_dm8.sql` 含 `COMMENT ON` 列注释。切换后端需在 `application.yml` 中改 `spring.datasource.url` 与 `driver-class-name`（`dm.jdbc.driver.DmDriver`）。
- 连接与查询：Spring Boot 自动配置 `DataSource`（HikariCP 连接池）+ `JdbcTemplate`；`application.yml` 配置 `keepalive-time` / `max-lifetime` / `connection-test-query` 防止空闲连接被中间设备断开。已删除 `Util.JdbcUtil` 及其反射映射。
- 仓储聚合：`JdbcConfigRepository` 聚合 `PortConfigDao` / `CertificateInfoDao` / `ServerOperationLogDao` / `ServerStatusInfoDao` / `ForwardRuleRepository`，各 DAO 使用显式 SQL 与 `RowMapper`；由 `AppConfig` 作为 Spring Bean 装配，多语句写入由 `TransactionTemplate` 管理。

> ⚠️ 字段命名约定：数据库列 snake_case，Java 字段 camelCase；每个 DAO 的 `RowMapper` 显式声明列到字段的映射，新增字段需同步补充。

---

## 二、表结构详解

### 2.1 `gw_port_config` — 端口配置表（核心）

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK AUTOINCREMENT | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `port` | INTEGER | INT | — | 监听端口（唯一业务键） |
| `jar_path` | TEXT | VARCHAR(512) | NULL | 插件 JAR 绝对路径 |
| `class_name` | TEXT | VARCHAR(256) | NULL | 插件类全限定名 |
| `status` | INTEGER | SMALLINT | 1 | 1启用/0禁用 |
| `create_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |
| `update_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |

> 转发与证书配置（url 规则、策略、超时、加密/加签证书）均从本表迁出，见 `gw_forward_rule`。本表只保留端口与插件基础配置。

### 2.2 `gw_forward_rule` — 转发规则表（核心）

一个端口可有多条规则；一条规则按 `receive_url` 匹配请求 url。

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK AUTOINCREMENT | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 监听端口 |
| `receive_url` | TEXT NOT NULL | VARCHAR(512) NOT NULL | — | 接收 url |
| `match_type` | INTEGER NOT NULL | SMALLINT | 0 | **0=精确匹配 1=前导匹配**（nginx 风格） |
| `target_url` | TEXT | VARCHAR(512) | NULL | 目标 url（转发时按此前缀替换 `receive_url` 改写 path，支持完整 URL） |
| `encrypt_mode` | INTEGER | SMALLINT | 0 | **0=不启用 1=加密 2=解密** |
| `encrypt_cert_name` | TEXT | VARCHAR(128) | NULL | 加密证书名称 → `gw_certificate_info.cert_name` |
| `sign_mode` | INTEGER | SMALLINT | 0 | **0=不启用 1=加签 2=解签** |
| `sign_cert_name` | TEXT | VARCHAR(128) | NULL | 加签证书名称 |
| `forward_strategy` | INTEGER | SMALLINT | 1 | 多目标聚合策略 1~4（插件可覆写） |
| `timeout_ms` | INTEGER | INT | 3000 | 超时（毫秒） |
| `status` | INTEGER | SMALLINT | 1 | 1启用/0禁用 |
| `create_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |
| `update_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |

**约束/索引**：`UNIQUE(port, receive_url, match_type)`；`idx_forward_rule_port(port)`；`idx_forward_rule_match(port, receive_url, match_type)`

**匹配规则**（`ForwardRuleRepositoryImpl.match`，nginx 风格）：
1. 先查精确匹配（`match_type=0` 且 `receive_url` 与 url 完全相等）→ 命中即返回；
2. 否则在前导匹配（`match_type=1` 且 url 以 `receive_url` 开头）中取**最长前缀**；
3. 都不命中返回 null。

**DAO**（`core.ForwardRuleRepository` / `Impl`）：`match(port,url)`、`findAllByPort(port)`、`findById`、`save`（含 targets 全量替换）、`delete`。

### 2.3 `gw_forward_rule_target` — 转发规则目标表（核心）

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK AUTOINCREMENT | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `rule_id` | INTEGER NOT NULL | BIGINT NOT NULL | — | → `gw_forward_rule.id` |
| `host` | TEXT NOT NULL | VARCHAR(128) NOT NULL | — | 目标 IP/主机名 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 目标端口 |
| `seq` | INTEGER | INT | 0 | 顺序 |
| `weight` | INTEGER | INT | 1 | 权重（预留） |

**约束/索引**：`idx_forward_rule_target_rule_id(rule_id)`（`rule_id → gw_forward_rule.id` 为逻辑关联，无数据库外键）

> 一条规则 1 个 target = 单目标直达；多个 target = 插件可并行扇出并按策略聚合。

### 2.4 `gw_certificate_info` — 证书信息表

一条证书记录即一个证书主体，**不区分"用于加密"还是"用于加签"**——由 `gw_forward_rule` 的 `encrypt_cert_name` / `sign_cert_name` 分别引用，同一证书可被两处复用。

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `cert_name` | TEXT NOT NULL | VARCHAR(128) NOT NULL | — | 证书名称（唯一业务键） |
| `cert_type` | TEXT | VARCHAR(32) | NULL | 证书类型（sign/encrypt） |
| `vendor` | TEXT | VARCHAR(64) | NULL | 厂商名称（SANSEC/WESTONE/INFOSEC 等） |
| `server_url` | TEXT | VARCHAR(512) | NULL | 服务器 URL |
| `username` | TEXT | VARCHAR(128) | NULL | 用户名 |
| `password` | TEXT | VARCHAR(256) | NULL | 密码（**明文**） |
| `cert_dn` | TEXT | VARCHAR(512) | NULL | 证书 DN |
| `cert_sn` | TEXT | VARCHAR(256) | NULL | 证书序列号 |
| `ext_data` | TEXT | VARCHAR(2048) | NULL | 扩展数据（JSON） |
| `expire_time` | TEXT | VARCHAR(8) | 空串 | 证书到期时间，8 位 `yyyyMMdd`，空串=未设置 |
| `status` | INTEGER | SMALLINT | 1 | 1启用/0禁用 |
| `create_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |
| `update_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |

**索引**：`idx_certificate_info_cert_name`、`idx_certificate_info_cert_type`、`idx_certificate_info_status`

### 2.5 `gw_server_status_info` — Server 状态信息表

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 端口（业务键） |
| `running` | INTEGER | SMALLINT | 0 | 1运行/0停止 |
| `start_time` | INTEGER | BIGINT | NULL | 启动时间戳（毫秒） |
| `stop_time` | INTEGER | BIGINT | NULL | 停止时间戳（毫秒） |
| `restart_count` | INTEGER | INT | 0 | 重启次数 |
| `config_id` | INTEGER | BIGINT | NULL | → `gw_port_config.id` |
| `plugin_name` | TEXT | VARCHAR(256) | NULL | 插件名称 |
| `channel_id` | TEXT | VARCHAR(128) | NULL | Netty Channel ID |
| `class_loader_info` | TEXT | VARCHAR(512) | NULL | ClassLoader 信息 |
| `status` | INTEGER | SMALLINT | 1 | 1启用/0禁用 |
| `create_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |
| `update_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |

### 2.6 `gw_server_operation_log` — Server 操作日志表

| 列名 | 类型（SQLite） | 类型（DM8） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT IDENTITY(1, 1) | 自增 | 主键 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 端口 |
| `operation_type` | TEXT NOT NULL | VARCHAR(32) NOT NULL | — | `start`/`stop`/`reload` 等 |
| `operation_desc` | TEXT | VARCHAR(256) | NULL | 操作描述 |
| `operator` | TEXT | VARCHAR(64) | NULL | 操作人 |
| `ip_address` | TEXT | VARCHAR(64) | NULL | 操作 IP |
| `request_data` | TEXT | CLOB | NULL | 请求数据 |
| `response_data` | TEXT | CLOB | NULL | 响应数据 |
| `result_status` | TEXT | VARCHAR(16) | NULL | 结果（success/failure） |
| `error_message` | TEXT | CLOB | NULL | 错误信息 |
| `duration_ms` | INTEGER | BIGINT | NULL | 耗时 |
| `create_time` | INTEGER | BIGINT | 0 | 毫秒时间戳，DAO 写入 |

---

## 三、SQLite 与 DM8 差异对照

| 维度 | SQLite | DM8 |
|------|--------|--------|
| 主键自增 | `INTEGER PRIMARY KEY AUTOINCREMENT` | `BIGINT IDENTITY(1, 1)` |
| 布尔/枚举 | `INTEGER` | `SMALLINT` |
| 大文本 | `TEXT` | `CLOB` |
| 时间字段 | 统一 `INTEGER` 毫秒时间戳 | 统一 `BIGINT` 毫秒时间戳；均由 DAO 显式写入 |
| 列注释 | 不支持 | `COMMENT ON` |
| 建表方式 | 手动执行 `init_sqlite.sql` | 手动执行 `init_dm8.sql` |

---

## 四、E-R 关系

```
gw_port_config (1) ──< (1) gw_server_status_info     (config_id → gw_port_config.id)
      │
      └── port ──< (*) gw_forward_rule            (按 port + url 匹配规则)
                          │
                          └── (1) ──< (*) gw_forward_rule_target   (rule_id 外键)

gw_certificate_info（独立证书库）：
  gw_forward_rule.encrypt_cert_name / sign_cert_name → gw_certificate_info.cert_name（逻辑关联）
```

> 所有关联均为逻辑关联，**建表语句中不含任何外键约束**；关联完整性由应用层保证。

---

## 五、已知注意点

1. **密码明文**：`gw_certificate_info.password` 明文，生产环境应收紧文件权限或接密钥管理。
2. **写入列名**：DAO 写入须用 snake_case 列名；现有 DAO 已遵循。
3. **规则匹配优先级**：精确匹配（`match_type=0`）永远优先于前导匹配（`match_type=1`）；多条前导命中取最长前缀。
4. **证书主体不区分用途**：`gw_certificate_info` 一条记录就是一张证书，`encrypt_cert_name` 与 `sign_cert_name` 可指向同一张。
5. **规则 targets 全量替换**：`ForwardRuleRepository.save()` 更新规则时先删光旧 targets 再重插。
6. **单连接共用**：`JdbcConfigRepository` 单 Connection，SQLite 高并发管理操作可能成瓶颈。

---

## 六、快速参考

- 建库：SQLite 手动执行 `init_sqlite.sql`；DM8 手动执行 `init_dm8.sql`；启动程序均不自动建表。
- 崩溃恢复：`SELECT * FROM gw_port_config WHERE status = 1`
- 按 url 匹配规则：`SELECT * FROM gw_forward_rule WHERE port=? AND status=1`（再按 match_type 精确/前导筛选）
- 规则目标：`SELECT * FROM gw_forward_rule_target WHERE rule_id=? ORDER BY seq`
- 管理入口（Spring Boot 内嵌 Tomcat，默认 `127.0.0.1:9000`）：`/start` `/stop` `/update` `/list` + `/rule/add` `/rule/update` `/rule/delete/{id}` `/rule/list?port=`
