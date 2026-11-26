# TCP-Gateway 数据库结构说明

> 适用版本：Java 11
> 默认存储：**SQLite**（启动自动建库建表，无需手动初始化）
> 可选后端：**Oracle**（提供 `init_oracle.sql` + 注释化的列说明）
> 初始化脚本：`src/main/resources/sql/init_sqlite.sql`、`init_oracle.sql`

---

## 一、总体说明

网关通过 JDBC 持久化配置与运行态数据，共 **4 张表**：

| 表名 | 用途 | 是否核心 |
|------|------|----------|
| `port_config` | 端口 / 插件 / 协议 / 加解密证书配置（网关启动与崩溃恢复的唯一数据源） | ✅ 核心 |
| `certificate_info` | 证书信息库（签名/加密服务器连接参数，可被复用） | 辅助 |
| `server_status_info` | 各端口运行时状态快照 | 辅助 |
| `server_operation_log` | 管理操作审计日志 | 辅助 |

- **SQLite**：`Bootstrap` 默认以命令行参数第 1 个为 db 路径（缺省 `data/tcp_gateway.db`），通过 `SqliteConfigRepository` 自动执行 `init_sqlite.sql` 建表。
- **Oracle**：列名与 SQLite 一致（snake_case），区别在于类型与自增实现（Oracle 用 `GENERATED ALWAYS AS IDENTITY`）；`init_oracle.sql` 还包含 `COMMENT ON` 列注释。业务代码层对两者透明。
- 连接管理：`Util.JdbcUtil` 统一封装连接获取、查询（`ListQueryByDataBean` 自动做 snake_case→camelCase 映射）与增删改。

> ⚠️ 字段命名约定：数据库列一律 **snake_case**（`jar_path`），Java Bean 字段为 **camelCase**（`jarPath`）。读取路径 `JdbcUtil.ListQueryByDataBean` 已通过 `snakeToCamel` 转换；**写入/更新路径的 SQL 列名须由 DAO 层保证与数据库 snake_case 列名一致**（见文末「已知注意点」）。

---

## 二、表结构详解

### 2.1 `port_config` — 接口配置表（核心）

网关启动和崩溃恢复时 `SELECT * FROM port_config WHERE status = 1` 拉起所有启用端口，是**最关键的一张表**。

| 列名 | 类型（SQLite） | 类型（Oracle） | 默认值 | 可空 | 说明 |
|------|----------------|----------------|--------|------|------|
| `id` | INTEGER PK AUTOINCREMENT | BIGINT PK IDENTITY | 自增 | 否 | 主键 |
| `port` | INTEGER | INT | — | 否 | 监听端口号（唯一业务键） |
| `jar_path` | TEXT | VARCHAR2(512) | NULL | 是 | 插件 JAR 绝对路径 |
| `class_name` | TEXT | VARCHAR2(256) | NULL | 是 | 插件类全限定名 |
| `length_header_length` | INTEGER | INT | 0 | 是 | 长度头字节数：`0`=无头透传，`2`/`4`=定长头 |
| `need_decrypt` | INTEGER | SMALLINT | 1 | 是 | 是否调用插件 `decrypt`（1是/0否） |
| `need_encrypt` | INTEGER | SMALLINT | 1 | 是 | 是否调用插件 `encrypt` |
| `need_verify` | INTEGER | SMALLINT | 1 | 是 | 是否调用插件 `verify` |
| `need_sign` | INTEGER | SMALLINT | 1 | 是 | 是否调用插件 `sign` |
| `sign_server_url` | TEXT | VARCHAR2(512) | NULL | 是 | 签名服务器 URL（注入 `CertificateContext.serverURL`） |
| `sign_server_username` | TEXT | VARCHAR2(128) | NULL | 是 | 签名用户名 |
| `sign_server_password` | TEXT | VARCHAR2(256) | NULL | 是 | 签名密码（**明文存储，注意安全**） |
| `sign_cert_dn` | TEXT | VARCHAR2(512) | NULL | 是 | 签名证书 DN |
| `sign_cert_sn` | TEXT | VARCHAR2(256) | NULL | 是 | 签名证书 SN |
| `encrypt_server_url` | TEXT | VARCHAR2(512) | NULL | 是 | 加密服务器 URL |
| `encrypt_server_username` | TEXT | VARCHAR2(128) | NULL | 是 | 加密用户名 |
| `encrypt_server_password` | TEXT | VARCHAR2(256) | NULL | 是 | 加密密码（**明文存储，注意安全**） |
| `encrypt_cert_dn` | TEXT | VARCHAR2(512) | NULL | 是 | 加密证书 DN |
| `encrypt_cert_sn` | TEXT | VARCHAR2(256) | NULL | 是 | 加密证书 SN |
| `status` | INTEGER | SMALLINT | 1 | 是 | 状态：`1`=启用，`0`=禁用 |
| `create_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 是 | 创建时间 |
| `update_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 是 | 更新时间 |

**索引**：`idx_port_config_port(port)`、`idx_port_config_status(status)`

**DAO 访问**（`repository.PortConfigDaoImpl`）：
- `findAllEnabled()` → `WHERE status=1`（崩溃恢复、全量 `/start`）
- `findByPort(int)` → `WHERE port=?`
- `saveOrUpdate()` → `id>0` 走 `update`，否则 `executeInsert`
- `delete(int port)`

**Java 字段↔列映射**：`jarPath↔jar_path`、`className↔class_name`、`lengthHeaderLength↔length_header_length`、`needDecrypt↔need_decrypt`、…（证书引用 `signCertId↔sign_cert_id`、`encryptCertId↔encrypt_cert_id`；原 10 个内联设备字段 `sign_server_url` 等已废弃删除，凭据统一迁至 `certificate_info`）。

---

### 2.2 `certificate_info` — 证书信息表

预置/复用签名与加密服务器连接参数的证书库。

| 列名 | 类型（SQLite） | 类型（Oracle） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT PK IDENTITY | 自增 | 主键 |
| `cert_name` | TEXT NOT NULL | VARCHAR2(128) NOT NULL | — | 证书名称（唯一业务键） |
| `cert_type` | TEXT | VARCHAR2(32) | NULL | 证书类型：`sign` / `encrypt` 等 |
| `server_url` | TEXT | VARCHAR2(512) | NULL | 服务器 URL |
| `username` | TEXT | VARCHAR2(128) | NULL | 用户名 |
| `password` | TEXT | VARCHAR2(256) | NULL | 密码（**明文**） |
| `cert_dn` | TEXT | VARCHAR2(512) | NULL | 证书 DN |
| `cert_sn` | TEXT | VARCHAR2(256) | NULL | 证书 SN |
| `ext_data` | TEXT | VARCHAR2(2048) | NULL | 扩展数据（JSON 格式） |
| `status` | INTEGER | SMALLINT | 1 | 状态：1启用/0禁用 |
| `create_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 创建时间 |
| `update_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 更新时间 |

**索引**：`idx_certificate_info_cert_name(cert_name)`、`idx_certificate_info_cert_type(cert_type)`、`idx_certificate_info_status(status)`

**DAO**（`CertificateInfoDaoImpl`）：`findAll`、`findByStatus`、`findById`、`findByCertName`、`findByCertType`、`insert`、`update`、`delete`、`countByCertType`。

---

### 2.3 `server_status_info` — Server 状态信息表

记录每个端口的运行态快照，便于监控与运维查询。

| 列名 | 类型（SQLite） | 类型（Oracle） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT PK IDENTITY | 自增 | 主键 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 端口号（业务键） |
| `running` | INTEGER | SMALLINT | 0 | 运行状态：1运行中/0已停止 |
| `start_time` | INTEGER | BIGINT | NULL | 启动时间戳（毫秒） |
| `stop_time` | INTEGER | BIGINT | NULL | 停止时间戳（毫秒） |
| `restart_count` | INTEGER | INT | 0 | 重启次数 |
| `config_id` | INTEGER | BIGINT | NULL | 关联的 `port_config.id` |
| `plugin_name` | TEXT | VARCHAR2(256) | NULL | 插件名称 |
| `channel_id` | TEXT | VARCHAR2(128) | NULL | Netty Channel ID |
| `class_loader_info` | TEXT | VARCHAR2(512) | NULL | ClassLoader 信息（热更新诊断） |
| `status` | INTEGER | SMALLINT | 1 | 状态：1启用/0禁用 |
| `create_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 创建时间 |
| `update_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 更新时间 |

**索引**：`idx_server_status_info_port(port)`、`idx_server_status_info_status(status)`

**DAO**（`ServerStatusInfoDaoImpl`）：`findRunningServers`（`running=1`）、`updateRunningStatus`、`incrementRestartCount`、`countRunning` 等。

---

### 2.4 `server_operation_log` — Server 操作日志表

管理 API（start/stop/reload 等）的审计日志，仅插入与查询，不更新。

| 列名 | 类型（SQLite） | 类型（Oracle） | 默认值 | 说明 |
|------|----------------|----------------|--------|------|
| `id` | INTEGER PK | BIGINT PK IDENTITY | 自增 | 主键 |
| `port` | INTEGER NOT NULL | INT NOT NULL | — | 端口号 |
| `operation_type` | TEXT NOT NULL | VARCHAR2(32) NOT NULL | — | 操作类型：`start`/`stop`/`restart`/`reload` 等 |
| `operation_desc` | TEXT | VARCHAR2(256) | NULL | 操作描述 |
| `operator` | TEXT | VARCHAR2(64) | NULL | 操作人 |
| `ip_address` | TEXT | VARCHAR2(64) | NULL | 操作 IP |
| `request_data` | TEXT | CLOB | NULL | 请求数据 |
| `response_data` | TEXT | CLOB | NULL | 响应数据 |
| `result_status` | TEXT | VARCHAR2(16) | NULL | 结果：`success`/`failure` |
| `error_message` | TEXT | CLOB | NULL | 错误信息 |
| `duration_ms` | INTEGER | BIGINT | NULL | 操作耗时（毫秒） |
| `create_time` | TEXT | TIMESTAMP | CURRENT_TIMESTAMP | 操作时间 |

**索引**：`idx_server_operation_log_port(port)`、`idx_server_operation_log_operation_type(operation_type)`、`idx_server_operation_log_create_time(create_time)`

**DAO**（`ServerOperationLogDaoImpl`）：丰富的按 `port`/`operation_type`/`operator`/`result_status`/时间范围查询；`deleteByTimeRange` 可用于日志清理。

---

## 三、SQLite 与 Oracle 差异对照

| 维度 | SQLite | Oracle |
|------|--------|--------|
| 主键自增 | `INTEGER PRIMARY KEY AUTOINCREMENT` | `BIGINT` + `GENERATED ALWAYS AS IDENTITY` |
| 布尔字段 | `INTEGER`（0/1） | `SMALLINT`（0/1） |
| 大文本 | `TEXT` | `CLOB`（`request_data`/`response_data`/`error_message`） |
| 时间字段 | `TEXT`（字符串时间戳，CURRENT_TIMESTAMP 为 `YYYY-MM-DD HH:MM:SS`） | `TIMESTAMP` |
| 列注释 | 不支持 | `COMMENT ON` 提供完整中文注释 |
| 启动方式 | 自动建表（`SqliteConfigRepository.initTables`） | 需手动执行 `init_oracle.sql` |

---

## 四、E-R 关系

```
port_config (1) ──< (1) server_status_info   (config_id 关联 port_config.id)
                          │
                          ├── port 关联 server_operation_log.port
                          └── port 关联 port_config.port（运行时回写）

certificate_info 为独立证书库，当前由 port_config 的
sign_* / encrypt_* 字段冗余存放实际使用值（未做外键引用）。
```

> 关系为**逻辑关联**，数据库层面未建外键约束。

---

## 五、已知注意点（使用与维护时务必留意）

1. **密码明文存储**：`port_config` 与 `certificate_info` 的 `password` 字段均为明文，生产环境建议数据库文件权限收紧或接入密钥管理。
2. **写入/更新列名一致性**：读取路径 `ListQueryByDataBean` 已做 snake_case→camelCase 转换；但 `executeUpdate(table, colMap, ...)` 直接把 map 的 key 当作 SQL 列名使用，DAO 在 `update()` 中传入的是 Java 字段名（如 `jarPath`），**与数据库 snake_case 列名（`jar_path`）不一致**，更新语句会报「列不存在」。涉及 `port_config`/`certificate_info`/`server_status_info` 的 `update` 时，需确认 DAO 已把 key 改为 snake_case，或在 `executeUpdate` 中统一做命名转换。
3. **`create_time` 类型差异**：SQLite 为字符串，`findByTimeRange` 等按时间范围查询在 SQLite 下是字符串比较，长时间跨度的范围查询需注意格式一致性；Oracle 为原生 `TIMESTAMP`，语义更严谨。
4. **无自动清理**：`server_operation_log` / `server_status_info` 只有插入与查询，需运维侧定期 `deleteByTimeRange` 或外部脚本清理，避免 SQLite 文件无限增长。
5. **单连接共用**：`JdbcConfigRepository` 持有单个 `Connection`，SQLite 下为单连接顺序访问，高并发管理操作可能成为瓶颈；生产建议换连接池或 Oracle 后端。

---

## 六、快速参考

- 建库：SQLite 无需手动建表，启动即建；Oracle 手动跑 `init_oracle.sql`。
- 核心查询（崩溃恢复）：`SELECT * FROM port_config WHERE status = 1`
- 常用索引：`port_config(port)`、`port_config(status)`、`server_operation_log(create_time)`
- 管理入口：HTTP 9000 → `/update` `/start` `/stop` `/list`（见 `PLUGIN_GUIDE.md`）
