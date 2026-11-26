-- ==============================================
-- TCP Gateway 数据库初始化脚本 (SQLite)
-- ==============================================

-- 表1：接口配置表
CREATE TABLE port_config (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    port            INTEGER NOT NULL,
    jar_path        TEXT,
    class_name      TEXT,
    length_header_length INTEGER DEFAULT 0,
    need_decrypt    INTEGER DEFAULT 1,
    need_encrypt    INTEGER DEFAULT 1,
    need_verify     INTEGER DEFAULT 1,
    need_sign       INTEGER DEFAULT 1,
    -- 证书引用（取代原 10 个内联设备字段）：指向 certificate_info.id
    sign_cert_id     INTEGER,
    encrypt_cert_id  INTEGER,
    status          INTEGER DEFAULT 1,
    create_time     TEXT DEFAULT CURRENT_TIMESTAMP,
    update_time     TEXT DEFAULT CURRENT_TIMESTAMP,
    -- v2 转发
    server_group_name    TEXT,
    forward_strategy     INTEGER DEFAULT 1,
    forward_timeout_ms   INTEGER DEFAULT 3000
);

CREATE INDEX idx_port_config_port ON port_config(port);
CREATE INDEX idx_port_config_status ON port_config(status);


-- 表2：证书信息表
CREATE TABLE certificate_info (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    cert_name       TEXT NOT NULL,
    cert_type       TEXT,
    vendor          TEXT,
    server_url      TEXT,
    username        TEXT,
    password        TEXT,
    cert_dn         TEXT,
    cert_sn         TEXT,
    ext_data        TEXT,
    status          INTEGER DEFAULT 1,
    create_time     TEXT DEFAULT CURRENT_TIMESTAMP,
    update_time     TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_certificate_info_cert_name ON certificate_info(cert_name);
CREATE INDEX idx_certificate_info_cert_type ON certificate_info(cert_type);
CREATE INDEX idx_certificate_info_status ON certificate_info(status);


-- 表3：Server状态信息表
CREATE TABLE server_status_info (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    port            INTEGER NOT NULL,
    running         INTEGER DEFAULT 0,
    start_time      INTEGER,
    stop_time       INTEGER,
    restart_count   INTEGER DEFAULT 0,
    config_id       INTEGER,
    plugin_name     TEXT,
    channel_id      TEXT,
    class_loader_info TEXT,
    status          INTEGER DEFAULT 1,
    create_time     TEXT DEFAULT CURRENT_TIMESTAMP,
    update_time     TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_server_status_info_port ON server_status_info(port);
CREATE INDEX idx_server_status_info_status ON server_status_info(status);


-- 表4：Server操作日志表
CREATE TABLE server_operation_log (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    port            INTEGER NOT NULL,
    operation_type  TEXT NOT NULL,
    operation_desc  TEXT,
    operator        TEXT,
    ip_address      TEXT,
    request_data    TEXT,
    response_data   TEXT,
    result_status   TEXT,
    error_message   TEXT,
    duration_ms     INTEGER,
    create_time     TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_server_operation_log_port ON server_operation_log(port);
CREATE INDEX idx_server_operation_log_operation_type ON server_operation_log(operation_type);
CREATE INDEX idx_server_operation_log_create_time ON server_operation_log(create_time);


-- 表5：服务器组表（v2 转发）
CREATE TABLE server_group (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    name                TEXT NOT NULL UNIQUE,
    description         TEXT,
    default_timeout_ms  INTEGER DEFAULT 3000,
    create_time         INTEGER,
    update_time         INTEGER
);

CREATE INDEX idx_server_group_name ON server_group(name);


-- 表6：服务器组节点表（v2 转发）
CREATE TABLE server_group_node (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    group_id    INTEGER NOT NULL,
    host        TEXT NOT NULL,
    port        INTEGER NOT NULL,
    timeout_ms  INTEGER DEFAULT 0,
    weight      INTEGER DEFAULT 1,
    seq         INTEGER DEFAULT 0,
    FOREIGN KEY(group_id) REFERENCES server_group(id)
);

CREATE INDEX idx_server_group_node_group_id ON server_group_node(group_id);
