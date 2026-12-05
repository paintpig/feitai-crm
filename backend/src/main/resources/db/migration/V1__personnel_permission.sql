CREATE TABLE IF NOT EXISTS sys_user (
    id                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    employee_id          BIGINT UNSIGNED NULL COMMENT '关联员工，可为空',
    username             VARCHAR(64)     NOT NULL COMMENT '登录账号',
    password_hash        VARCHAR(255)    NOT NULL COMMENT 'BCrypt 密码摘要',
    account_type         VARCHAR(20)     NOT NULL DEFAULT 'EMPLOYEE' COMMENT 'EMPLOYEE/SERVICE',
    status               TINYINT         NOT NULL DEFAULT 1 COMMENT '0停用 1启用',
    must_change_password TINYINT         NOT NULL DEFAULT 0,
    last_login_at        DATETIME        NULL,
    locked_until         DATETIME        NULL,
    created_by           BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at           DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by           BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at           DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                             ON UPDATE CURRENT_TIMESTAMP(3),
    deleted              TINYINT         NOT NULL DEFAULT 0,
    version              INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    UNIQUE KEY uk_user_employee (employee_id),
    KEY idx_user_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户账号';

CREATE TABLE IF NOT EXISTS hr_employee (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    employee_no         VARCHAR(32)     NOT NULL COMMENT '员工编号',
    full_name           VARCHAR(64)     NOT NULL COMMENT '姓名',
    gender              CHAR(1)         NULL COMMENT 'M/F/U',
    birth_date          DATE            NULL,
    mobile              VARCHAR(32)     NULL,
    email               VARCHAR(128)    NULL,
    id_card_cipher      VARCHAR(512)    NULL COMMENT '身份证密文',
    id_card_hash        CHAR(64)        NULL COMMENT '身份证明文哈希',
    hire_date           DATE            NULL,
    leave_date          DATE            NULL,
    employment_status   VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'
                            COMMENT 'ACTIVE/PROBATION/LEAVE/TERMINATED',
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_no (employee_no),
    KEY idx_employee_name (full_name),
    KEY idx_employee_mobile (mobile),
    KEY idx_employee_id_card_hash (id_card_hash),
    KEY idx_employee_status (employment_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='员工档案';

CREATE TABLE IF NOT EXISTS sys_org_unit (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    parent_id           BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '根节点为0',
    org_code            VARCHAR(64)     NOT NULL,
    org_name            VARCHAR(128)    NOT NULL,
    org_type            VARCHAR(20)     NOT NULL COMMENT 'COMPANY/DEPARTMENT/TEAM',
    tree_path           VARCHAR(500)    NOT NULL DEFAULT '/' COMMENT '例 /1/10/25/',
    level_no            INT             NOT NULL DEFAULT 1,
    leader_employee_id  BIGINT UNSIGNED NULL,
    sort_no             INT             NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_org_code (org_code),
    KEY idx_org_parent (parent_id),
    KEY idx_org_path (tree_path),
    KEY idx_org_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织单元树';

CREATE TABLE IF NOT EXISTS sys_position (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    position_code       VARCHAR(64)     NOT NULL,
    position_name       VARCHAR(128)    NOT NULL,
    job_level           VARCHAR(32)     NULL COMMENT '职位等级',
    sort_no             INT             NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_position_code (position_code),
    KEY idx_position_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='职位';

CREATE TABLE IF NOT EXISTS hr_employee_assignment (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    employee_id         BIGINT UNSIGNED NOT NULL,
    org_id              BIGINT UNSIGNED NOT NULL,
    position_id         BIGINT UNSIGNED NULL,
    manager_employee_id BIGINT UNSIGNED NULL COMMENT '直属上级',
    primary_flag        TINYINT         NOT NULL DEFAULT 0,
    effective_from      DATE            NOT NULL,
    effective_to        DATE            NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_assignment_employee (employee_id),
    KEY idx_assignment_org (org_id),
    KEY idx_assignment_position (position_id),
    KEY idx_assignment_effective (effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='员工组织及职位任职记录';

CREATE TABLE IF NOT EXISTS sys_role (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    role_code           VARCHAR(64)     NOT NULL,
    role_name           VARCHAR(128)    NOT NULL,
    built_in            TINYINT         NOT NULL DEFAULT 0 COMMENT '内置角色禁止删除',
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code),
    KEY idx_role_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色';

CREATE TABLE IF NOT EXISTS sys_permission (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    parent_id           BIGINT UNSIGNED NOT NULL DEFAULT 0,
    permission_code     VARCHAR(128)    NOT NULL COMMENT '唯一权限编码',
    permission_name     VARCHAR(128)    NOT NULL,
    permission_type     VARCHAR(20)     NOT NULL
                            COMMENT 'CATALOG/MENU/ACTION/API/FIELD',
    route_path          VARCHAR(255)    NULL,
    component_path      VARCHAR(255)    NULL,
    icon                VARCHAR(64)     NULL,
    http_method         VARCHAR(16)     NULL,
    api_pattern         VARCHAR(255)    NULL,
    sort_no             INT             NOT NULL DEFAULT 0,
    visible             TINYINT         NOT NULL DEFAULT 1,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (permission_code),
    KEY idx_permission_parent (parent_id),
    KEY idx_permission_type (permission_type),
    KEY idx_permission_api (http_method, api_pattern)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单、按钮、接口及字段权限资源';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id             BIGINT UNSIGNED NOT NULL,
    role_id             BIGINT UNSIGNED NOT NULL,
    grant_org_id        BIGINT UNSIGNED NULL COMMENT '授权生效组织',
    data_scope_type     VARCHAR(32)     NOT NULL DEFAULT 'SELF'
                            COMMENT 'ALL/ORG/ORG_TREE/SELF/CUSTOM',
    effective_from      DATETIME        NULL,
    effective_to        DATETIME        NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role_org (user_id, role_id, grant_org_id, data_scope_type),
    KEY idx_user_role_user (user_id),
    KEY idx_user_role_role (role_id),
    KEY idx_user_role_org (grant_org_id),
    KEY idx_user_role_effective (effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色及数据范围授权';

CREATE TABLE IF NOT EXISTS sys_role_permission (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    role_id             BIGINT UNSIGNED NOT NULL,
    permission_id       BIGINT UNSIGNED NOT NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_id, permission_id),
    KEY idx_role_permission_permission (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联';

CREATE TABLE IF NOT EXISTS sys_user_role_data_org (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_role_id        BIGINT UNSIGNED NOT NULL,
    org_id              BIGINT UNSIGNED NOT NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    version             INT             NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role_data_org (user_role_id, org_id),
    KEY idx_user_role_data_org_org (org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自定义数据范围组织';
