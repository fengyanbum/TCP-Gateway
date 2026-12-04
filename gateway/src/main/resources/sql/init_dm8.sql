-- ==============================================
-- TCP Gateway 数据库初始化脚本 (达梦 DM8)
-- 需手动执行；启动程序不会自动建表。
-- ==============================================

-- 表1：接口配置表
CREATE TABLE gw_port_config (
    id              BIGINT IDENTITY(1, 1),
    port            INT NOT NULL,
    jar_path        VARCHAR(512),
    class_name      VARCHAR(256),
    status          SMALLINT DEFAULT 1,
    create_time     BIGINT DEFAULT 0,
    update_time     BIGINT DEFAULT 0
);

ALTER TABLE gw_port_config ADD CONSTRAINT pk_port_config PRIMARY KEY (id);
COMMENT ON TABLE gw_port_config IS '接口配置表';
COMMENT ON COLUMN gw_port_config.id IS '主键ID';
COMMENT ON COLUMN gw_port_config.port IS '端口号';
COMMENT ON COLUMN gw_port_config.jar_path IS '插件JAR路径(文件名/相对/绝对,相对基于gateway.plugin-dir)';
COMMENT ON COLUMN gw_port_config.class_name IS '插件类全限定名';
COMMENT ON COLUMN gw_port_config.status IS '状态(1启用,0禁用)';
COMMENT ON COLUMN gw_port_config.create_time IS '创建时间';
COMMENT ON COLUMN gw_port_config.update_time IS '更新时间';


-- 表2：证书信息表
CREATE TABLE gw_certificate_info (
    id              BIGINT IDENTITY(1, 1),
    cert_name       VARCHAR(128) NOT NULL,
    cert_type       VARCHAR(32),
    vendor          VARCHAR(64),
    server_url      VARCHAR(512),
    username        VARCHAR(128),
    password        VARCHAR(256),
    cert_dn         VARCHAR(512),
    cert_sn         VARCHAR(256),
    ext_data        VARCHAR(2048),
    expire_time     VARCHAR(8) DEFAULT '', -- 证书到期时间，8 位 yyyyMMdd，空串=未设置
    status          SMALLINT DEFAULT 1,
    create_time     BIGINT DEFAULT 0,
    update_time     BIGINT DEFAULT 0
);

ALTER TABLE gw_certificate_info ADD CONSTRAINT pk_certificate_info PRIMARY KEY (id);
COMMENT ON TABLE gw_certificate_info IS '证书信息表';
COMMENT ON COLUMN gw_certificate_info.id IS '主键ID';
COMMENT ON COLUMN gw_certificate_info.cert_name IS '证书名称';
COMMENT ON COLUMN gw_certificate_info.cert_type IS '证书类型(sign签名/encrypt加密)';
COMMENT ON COLUMN gw_certificate_info.vendor IS '厂商名称(SANSEC/WESTONE/INFOSEC等)，按此路由设备客户端';
COMMENT ON COLUMN gw_certificate_info.server_url IS '服务器URL';
COMMENT ON COLUMN gw_certificate_info.username IS '用户名';
COMMENT ON COLUMN gw_certificate_info.password IS '密码';
COMMENT ON COLUMN gw_certificate_info.cert_dn IS '证书DN';
COMMENT ON COLUMN gw_certificate_info.cert_sn IS '证书序列号';
COMMENT ON COLUMN gw_certificate_info.ext_data IS '扩展数据(JSON格式)';
COMMENT ON COLUMN gw_certificate_info.expire_time IS '证书到期时间(yyyyMMdd,8位,空串=未设置)';
COMMENT ON COLUMN gw_certificate_info.status IS '状态(1启用,0禁用)';
COMMENT ON COLUMN gw_certificate_info.create_time IS '创建时间';
COMMENT ON COLUMN gw_certificate_info.update_time IS '更新时间';

CREATE INDEX idx_certificate_info_cert_name ON gw_certificate_info(cert_name);
CREATE INDEX idx_certificate_info_cert_type ON gw_certificate_info(cert_type);
CREATE INDEX idx_certificate_info_status ON gw_certificate_info(status);


-- 表3：Server状态信息表
CREATE TABLE gw_server_status_info (
    id              BIGINT IDENTITY(1, 1),
    port            INT NOT NULL,
    running         SMALLINT DEFAULT 0,
    start_time      BIGINT,
    stop_time       BIGINT,
    restart_count   INT DEFAULT 0,
    config_id       BIGINT,
    plugin_name     VARCHAR(256),
    channel_id      VARCHAR(128),
    class_loader_info VARCHAR(512),
    status          SMALLINT DEFAULT 1,
    create_time     BIGINT DEFAULT 0,
    update_time     BIGINT DEFAULT 0
);

ALTER TABLE gw_server_status_info ADD CONSTRAINT pk_server_status_info PRIMARY KEY (id);
COMMENT ON TABLE gw_server_status_info IS 'Server状态信息表';
COMMENT ON COLUMN gw_server_status_info.id IS '主键ID';
COMMENT ON COLUMN gw_server_status_info.port IS '端口号';
COMMENT ON COLUMN gw_server_status_info.running IS '运行状态(1运行中,0已停止)';
COMMENT ON COLUMN gw_server_status_info.start_time IS '启动时间戳(毫秒)';
COMMENT ON COLUMN gw_server_status_info.stop_time IS '停止时间戳(毫秒)';
COMMENT ON COLUMN gw_server_status_info.restart_count IS '重启次数';
COMMENT ON COLUMN gw_server_status_info.config_id IS '关联的port_config表ID';
COMMENT ON COLUMN gw_server_status_info.plugin_name IS '插件名称';
COMMENT ON COLUMN gw_server_status_info.channel_id IS 'Netty Channel ID';
COMMENT ON COLUMN gw_server_status_info.class_loader_info IS 'ClassLoader信息';
COMMENT ON COLUMN gw_server_status_info.status IS '状态(1启用,0禁用)';
COMMENT ON COLUMN gw_server_status_info.create_time IS '创建时间';
COMMENT ON COLUMN gw_server_status_info.update_time IS '更新时间';

CREATE INDEX idx_server_status_info_port ON gw_server_status_info(port);
CREATE INDEX idx_server_status_info_status ON gw_server_status_info(status);


-- 表4：Server操作日志表
CREATE TABLE gw_server_operation_log (
    id              BIGINT IDENTITY(1, 1),
    port            INT NOT NULL,
    operation_type  VARCHAR(32) NOT NULL,
    operation_desc  VARCHAR(256),
    operator        VARCHAR(64),
    ip_address      VARCHAR(64),
    request_data    CLOB,
    response_data   CLOB,
    result_status   VARCHAR(16),
    error_message   CLOB,
    duration_ms     BIGINT,
    create_time     BIGINT DEFAULT 0
);

ALTER TABLE gw_server_operation_log ADD CONSTRAINT pk_server_operation_log PRIMARY KEY (id);
COMMENT ON TABLE gw_server_operation_log IS 'Server操作日志表';
COMMENT ON COLUMN gw_server_operation_log.id IS '主键ID';
COMMENT ON COLUMN gw_server_operation_log.port IS '端口号';
COMMENT ON COLUMN gw_server_operation_log.operation_type IS '操作类型(start/stop/restart/reload等)';
COMMENT ON COLUMN gw_server_operation_log.operation_desc IS '操作描述';
COMMENT ON COLUMN gw_server_operation_log.operator IS '操作人';
COMMENT ON COLUMN gw_server_operation_log.ip_address IS '操作IP地址';
COMMENT ON COLUMN gw_server_operation_log.request_data IS '请求数据';
COMMENT ON COLUMN gw_server_operation_log.response_data IS '响应数据';
COMMENT ON COLUMN gw_server_operation_log.result_status IS '结果状态(success/failure)';
COMMENT ON COLUMN gw_server_operation_log.error_message IS '错误信息';
COMMENT ON COLUMN gw_server_operation_log.duration_ms IS '操作耗时(毫秒)';
COMMENT ON COLUMN gw_server_operation_log.create_time IS '操作时间';

CREATE INDEX idx_server_operation_log_port ON gw_server_operation_log(port);
CREATE INDEX idx_server_operation_log_operation_type ON gw_server_operation_log(operation_type);
CREATE INDEX idx_server_operation_log_create_time ON gw_server_operation_log(create_time);


-- 表5：转发规则表（port + receive_url + match_type 联合唯一，nginx 风格匹配）
CREATE TABLE gw_forward_rule (
    id                  BIGINT IDENTITY(1, 1),
    port                INT NOT NULL,
    receive_url         VARCHAR(512) NOT NULL,
    match_type          SMALLINT DEFAULT 0,          -- 0=精确 1=前导匹配
    target_url          VARCHAR(512),
    encrypt_mode        SMALLINT DEFAULT 0,          -- 0=不启用 1=加密 2=解密
    encrypt_cert_name   VARCHAR(128),
    sign_mode           SMALLINT DEFAULT 0,          -- 0=不启用 1=加签 2=解签
    sign_cert_name      VARCHAR(128),
    forward_strategy    SMALLINT DEFAULT 1,
    timeout_ms          INT DEFAULT 3000,
    status              SMALLINT DEFAULT 1,
    create_time         BIGINT,
    update_time         BIGINT
);

ALTER TABLE gw_forward_rule ADD CONSTRAINT pk_forward_rule PRIMARY KEY (id);
ALTER TABLE gw_forward_rule ADD CONSTRAINT uk_forward_rule UNIQUE (port, receive_url, match_type);
COMMENT ON TABLE gw_forward_rule IS '转发规则表';
COMMENT ON COLUMN gw_forward_rule.port IS '监听端口';
COMMENT ON COLUMN gw_forward_rule.receive_url IS '接收URL(精确值或前导前缀)';
COMMENT ON COLUMN gw_forward_rule.match_type IS '匹配方式 0=精确 1=前导匹配';
COMMENT ON COLUMN gw_forward_rule.target_url IS '目标URL(转发时改写path的前缀)';
COMMENT ON COLUMN gw_forward_rule.encrypt_mode IS '加密模式 0不启用 1加密 2解密';
COMMENT ON COLUMN gw_forward_rule.encrypt_cert_name IS '加密证书名称';
COMMENT ON COLUMN gw_forward_rule.sign_mode IS '加签模式 0不启用 1加签 2解签';
COMMENT ON COLUMN gw_forward_rule.sign_cert_name IS '加签证书名称';
COMMENT ON COLUMN gw_forward_rule.forward_strategy IS '多目标聚合策略 1~4';
COMMENT ON COLUMN gw_forward_rule.timeout_ms IS '超时(毫秒)';

CREATE INDEX idx_forward_rule_port ON gw_forward_rule(port);
CREATE INDEX idx_forward_rule_match ON gw_forward_rule(port, receive_url, match_type);


-- 表6：转发规则目标表
CREATE TABLE gw_forward_rule_target (
    id          BIGINT IDENTITY(1, 1),
    rule_id     BIGINT NOT NULL,
    host        VARCHAR(128) NOT NULL,
    port        INT NOT NULL,
    seq         INT DEFAULT 0,
    weight      INT DEFAULT 1
);

ALTER TABLE gw_forward_rule_target ADD CONSTRAINT pk_forward_rule_target PRIMARY KEY (id);
COMMENT ON TABLE gw_forward_rule_target IS '转发规则目标表';
COMMENT ON COLUMN gw_forward_rule_target.rule_id IS '规则ID';
COMMENT ON COLUMN gw_forward_rule_target.host IS '目标IP/主机名';
COMMENT ON COLUMN gw_forward_rule_target.port IS '目标端口';
COMMENT ON COLUMN gw_forward_rule_target.seq IS '目标序号';
COMMENT ON COLUMN gw_forward_rule_target.weight IS '权重';

CREATE INDEX idx_forward_rule_target_rule_id ON gw_forward_rule_target(rule_id);
