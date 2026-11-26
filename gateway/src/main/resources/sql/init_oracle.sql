-- ==============================================
-- TCP Gateway 数据库初始化脚本 (Oracle)
-- ==============================================

-- 表1：接口配置表
CREATE TABLE port_config (
    id              BIGINT,
    port            INT NOT NULL,
    jar_path        VARCHAR2(512),
    class_name      VARCHAR2(256),
    length_header_length INT DEFAULT 0,
    need_decrypt    SMALLINT DEFAULT 1,
    need_encrypt    SMALLINT DEFAULT 1,
    need_verify     SMALLINT DEFAULT 1,
    need_sign       SMALLINT DEFAULT 1,
    -- 证书引用（取代原 10 个内联设备字段）：指向 certificate_info.id
    sign_cert_id     NUMBER(19),
    encrypt_cert_id  NUMBER(19),
    status          SMALLINT DEFAULT 1,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    -- v2 转发
    server_group_name    VARCHAR2(128),
    forward_strategy     SMALLINT DEFAULT 1,
    forward_timeout_ms   INT DEFAULT 3000
);

ALTER TABLE port_config ADD CONSTRAINT pk_port_config PRIMARY KEY (id);
ALTER TABLE port_config MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE port_config ADD COMMENT ON TABLE port_config IS '接口配置表';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.id IS '主键ID';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.port IS '端口号';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.jar_path IS '插件JAR文件路径';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.class_name IS '插件类全限定名';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.length_header_length IS '长度头长度(0无,2两字节,4四字节)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.need_decrypt IS '是否需要解密(1是,0否)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.need_encrypt IS '是否需要加密(1是,0否)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.need_verify IS '是否需要验签(1是,0否)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.need_sign IS '是否需要签名(1是,0否)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.sign_cert_id IS '签名证书引用(certificate_info.id, cert_type=SIGN)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.encrypt_cert_id IS '加密证书引用(certificate_info.id, cert_type=ENCRYPT)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.status IS '状态(1启用,0禁用)';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.create_time IS '创建时间';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.update_time IS '更新时间';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.server_group_name IS '绑定的服务器组名称';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.forward_strategy IS '默认聚合策略1=FIRST_RESPONSE 2=LAST 3=FIRST_SUCCESS 4=FIRST_FAILURE';
ALTER TABLE port_config ADD COMMENT ON COLUMN port_config.forward_timeout_ms IS '默认每节点超时(毫秒)';


-- 表2：证书信息表
CREATE TABLE certificate_info (
    id              BIGINT,
    cert_name       VARCHAR2(128) NOT NULL,
    cert_type       VARCHAR2(32),
    vendor          VARCHAR2(64),
    server_url      VARCHAR2(512),
    username        VARCHAR2(128),
    password        VARCHAR2(256),
    cert_dn         VARCHAR2(512),
    cert_sn         VARCHAR2(256),
    ext_data        VARCHAR2(2048),
    status          SMALLINT DEFAULT 1,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE certificate_info ADD CONSTRAINT pk_certificate_info PRIMARY KEY (id);
ALTER TABLE certificate_info MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE certificate_info ADD COMMENT ON TABLE certificate_info IS '证书信息表';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.id IS '主键ID';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.cert_name IS '证书名称';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.cert_type IS '证书类型(sign签名/encrypt加密)';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.vendor IS '厂商名称(SANSEC/WESTONE/INFOSEC等)，按此路由设备客户端';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.server_url IS '服务器URL';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.username IS '用户名';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.password IS '密码';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.cert_dn IS '证书DN';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.cert_sn IS '证书序列号';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.ext_data IS '扩展数据(JSON格式)';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.status IS '状态(1启用,0禁用)';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.create_time IS '创建时间';
ALTER TABLE certificate_info ADD COMMENT ON COLUMN certificate_info.update_time IS '更新时间';


-- 表3：Server状态信息表
CREATE TABLE server_status_info (
    id              BIGINT,
    port            INT NOT NULL,
    running         SMALLINT DEFAULT 0,
    start_time      BIGINT,
    stop_time       BIGINT,
    restart_count   INT DEFAULT 0,
    config_id       BIGINT,
    plugin_name     VARCHAR2(256),
    channel_id      VARCHAR2(128),
    class_loader_info VARCHAR2(512),
    status          SMALLINT DEFAULT 1,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE server_status_info ADD CONSTRAINT pk_server_status_info PRIMARY KEY (id);
ALTER TABLE server_status_info MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE server_status_info ADD COMMENT ON TABLE server_status_info IS 'Server状态信息表';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.id IS '主键ID';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.port IS '端口号';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.running IS '运行状态(1运行中,0已停止)';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.start_time IS '启动时间戳(毫秒)';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.stop_time IS '停止时间戳(毫秒)';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.restart_count IS '重启次数';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.config_id IS '关联的port_config表ID';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.plugin_name IS '插件名称';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.channel_id IS 'Netty Channel ID';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.class_loader_info IS 'ClassLoader信息';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.status IS '状态(1启用,0禁用)';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.create_time IS '创建时间';
ALTER TABLE server_status_info ADD COMMENT ON COLUMN server_status_info.update_time IS '更新时间';


-- 表4：Server操作日志表
CREATE TABLE server_operation_log (
    id              BIGINT,
    port            INT NOT NULL,
    operation_type  VARCHAR2(32) NOT NULL,
    operation_desc  VARCHAR2(256),
    operator        VARCHAR2(64),
    ip_address      VARCHAR2(64),
    request_data    CLOB,
    response_data   CLOB,
    result_status   VARCHAR2(16),
    error_message   CLOB,
    duration_ms     BIGINT,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE server_operation_log ADD CONSTRAINT pk_server_operation_log PRIMARY KEY (id);
ALTER TABLE server_operation_log MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE server_operation_log ADD COMMENT ON TABLE server_operation_log IS 'Server操作日志表';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.id IS '主键ID';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.port IS '端口号';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.operation_type IS '操作类型(start/stop/restart/reload等)';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.operation_desc IS '操作描述';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.operator IS '操作人';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.ip_address IS '操作IP地址';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.request_data IS '请求数据';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.response_data IS '响应数据';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.result_status IS '结果状态(success/failure)';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.error_message IS '错误信息';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.duration_ms IS '操作耗时(毫秒)';
ALTER TABLE server_operation_log ADD COMMENT ON COLUMN server_operation_log.create_time IS '操作时间';


-- 表5：服务器组表（v2 转发）
CREATE TABLE server_group (
    id                  BIGINT,
    name                VARCHAR2(128) NOT NULL,
    description         VARCHAR2(512),
    default_timeout_ms  INT DEFAULT 3000,
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE server_group ADD CONSTRAINT pk_server_group PRIMARY KEY (id);
ALTER TABLE server_group MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE server_group ADD CONSTRAINT uk_server_group_name UNIQUE (name);
CREATE INDEX idx_server_group_name ON server_group(name);


-- 表6：服务器组节点表（v2 转发）
CREATE TABLE server_group_node (
    id          BIGINT,
    group_id    BIGINT NOT NULL,
    host        VARCHAR2(128) NOT NULL,
    port        INT NOT NULL,
    timeout_ms  INT DEFAULT 0,
    weight      INT DEFAULT 1,
    seq         INT DEFAULT 0
);

ALTER TABLE server_group_node ADD CONSTRAINT pk_server_group_node PRIMARY KEY (id);
ALTER TABLE server_group_node MODIFY COLUMN id BIGINT GENERATED ALWAYS AS IDENTITY;
ALTER TABLE server_group_node ADD CONSTRAINT fk_sgn_group FOREIGN KEY (group_id) REFERENCES server_group(id);
CREATE INDEX idx_server_group_node_group_id ON server_group_node(group_id);
