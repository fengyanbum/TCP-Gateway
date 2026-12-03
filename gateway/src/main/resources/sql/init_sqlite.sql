-- ==============================================
-- TCP Gateway 数据库初始化脚本 (SQLite)
-- 需手动执行；启动程序不会自动建表。
-- ==============================================

-- 表1：接口配置表
CREATE TABLE gw_port_config (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    port            INTEGER NOT NULL,
    jar_path        TEXT,
    class_name      TEXT,
    status          INTEGER DEFAULT 1,
    create_time     INTEGER DEFAULT 0,
    update_time     INTEGER DEFAULT 0
);

CREATE INDEX idx_port_config_port ON gw_port_config(port);
CREATE INDEX idx_port_config_status ON gw_port_config(status);


-- 表2：证书信息表
CREATE TABLE gw_certificate_info (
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
    expire_time     TEXT DEFAULT '',     -- 证书到期时间，8 位 yyyyMMdd，空串=未设置
    status          INTEGER DEFAULT 1,
    create_time     INTEGER DEFAULT 0,
    update_time     INTEGER DEFAULT 0
);

CREATE INDEX idx_certificate_info_cert_name ON gw_certificate_info(cert_name);
CREATE INDEX idx_certificate_info_cert_type ON gw_certificate_info(cert_type);
CREATE INDEX idx_certificate_info_status ON gw_certificate_info(status);


-- 表3：Server状态信息表
CREATE TABLE gw_server_status_info (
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
    create_time     INTEGER DEFAULT 0,
    update_time     INTEGER DEFAULT 0
);

CREATE INDEX idx_server_status_info_port ON gw_server_status_info(port);
CREATE INDEX idx_server_status_info_status ON gw_server_status_info(status);


-- 表4：Server操作日志表
CREATE TABLE gw_server_operation_log (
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
    create_time     INTEGER DEFAULT 0
);

CREATE INDEX idx_server_operation_log_port ON gw_server_operation_log(port);
CREATE INDEX idx_server_operation_log_operation_type ON gw_server_operation_log(operation_type);
CREATE INDEX idx_server_operation_log_create_time ON gw_server_operation_log(create_time);


-- 表5：转发规则表（port + receive_url 联合主键，nginx 风格匹配）
CREATE TABLE gw_forward_rule (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    port                INTEGER NOT NULL,
    receive_url         TEXT NOT NULL,
    match_type          INTEGER NOT NULL DEFAULT 0,  -- 0=精确 1=前导匹配
    target_url          TEXT,
    encrypt_mode        INTEGER DEFAULT 0,           -- 0=不启用 1=加密 2=解密
    encrypt_cert_name   TEXT,
    sign_mode           INTEGER DEFAULT 0,           -- 0=不启用 1=加签 2=解签
    sign_cert_name      TEXT,
    forward_strategy    INTEGER DEFAULT 1,           -- 多目标聚合策略 1~4
    timeout_ms          INTEGER DEFAULT 3000,
    status              INTEGER DEFAULT 1,
    create_time         INTEGER,
    update_time         INTEGER,
    UNIQUE(port, receive_url, match_type)
);

CREATE INDEX idx_forward_rule_port ON gw_forward_rule(port);
CREATE INDEX idx_forward_rule_match ON gw_forward_rule(port, receive_url, match_type);


-- 表6：转发规则目标表（一条规则可对应 1~N 个目标 server）
CREATE TABLE gw_forward_rule_target (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    rule_id     INTEGER NOT NULL,
    host        TEXT NOT NULL,
    port        INTEGER NOT NULL,
    seq         INTEGER DEFAULT 0,
    weight      INTEGER DEFAULT 1
);

CREATE INDEX idx_forward_rule_target_rule_id ON gw_forward_rule_target(rule_id);
