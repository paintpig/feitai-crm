ALTER TABLE erp_equipment
    ADD COLUMN line_id BIGINT UNSIGNED NULL AFTER workshop_id,
    ADD COLUMN equipment_type VARCHAR(64) NULL AFTER equipment_name,
    ADD COLUMN specification VARCHAR(128) NULL AFTER equipment_type,
    ADD COLUMN manufacturer VARCHAR(128) NULL AFTER specification,
    ADD COLUMN purchase_date DATE NULL AFTER manufacturer,
    ADD COLUMN maintenance_cycle_days INT NOT NULL DEFAULT 30 AFTER purchase_date,
    ADD COLUMN last_maintenance_date DATE NULL AFTER maintenance_cycle_days,
    ADD COLUMN manager_name VARCHAR(64) NULL AFTER last_maintenance_date,
    ADD COLUMN remark VARCHAR(500) NULL AFTER manager_name,
    ADD KEY idx_erp_equipment_line (line_id),
    ADD KEY idx_erp_equipment_type (equipment_type);

CREATE TABLE IF NOT EXISTS eq_check_template (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    template_code       VARCHAR(32)     NOT NULL,
    equipment_type      VARCHAR(64)     NOT NULL,
    item_name           VARCHAR(128)    NOT NULL,
    check_method        VARCHAR(64)     NULL,
    sort_no             INT             NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_check_template_sort (template_code, sort_no),
    KEY idx_eq_check_template_type (equipment_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备点检模板';

CREATE TABLE IF NOT EXISTS eq_check_record (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    check_no            VARCHAR(64)     NOT NULL,
    equipment_id        BIGINT UNSIGNED NOT NULL,
    check_month         DATE            NOT NULL,
    checker             VARCHAR(64)     NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    confirmed_at        DATETIME(3)     NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_check_no (check_no),
    UNIQUE KEY uk_eq_check_equipment_month (equipment_id, check_month),
    KEY idx_eq_check_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备点检月报';

CREATE TABLE IF NOT EXISTS eq_check_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    record_id           BIGINT UNSIGNED NOT NULL,
    equipment_id        BIGINT UNSIGNED NOT NULL,
    template_id         BIGINT UNSIGNED NOT NULL,
    check_date          DATE            NOT NULL,
    check_result        VARCHAR(8)      NOT NULL,
    abnormal_description VARCHAR(500)   NULL,
    downtime_id         BIGINT UNSIGNED NULL,
    maintenance_id      BIGINT UNSIGNED NULL,
    checker             VARCHAR(64)     NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_check_item_day (record_id, check_date, template_id),
    KEY idx_eq_check_item_equipment (equipment_id, check_date),
    KEY idx_eq_check_item_downtime (downtime_id),
    KEY idx_eq_check_item_maintenance (maintenance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备点检明细';

CREATE TABLE IF NOT EXISTS eq_downtime (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    downtime_no         VARCHAR(64)     NOT NULL,
    equipment_id        BIGINT UNSIGNED NOT NULL,
    line_id             BIGINT UNSIGNED NULL,
    shift_id            BIGINT UNSIGNED NULL,
    downtime_type       VARCHAR(32)     NOT NULL,
    started_at          DATETIME(3)     NOT NULL,
    ended_at            DATETIME(3)     NULL,
    duration_minutes    INT             NOT NULL DEFAULT 0,
    reason              VARCHAR(500)    NULL,
    handler             VARCHAR(64)     NULL,
    maintenance_id      BIGINT UNSIGNED NULL,
    source_check_item_id BIGINT UNSIGNED NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'OPEN',
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_downtime_no (downtime_no),
    KEY idx_eq_downtime_equipment (equipment_id, status),
    KEY idx_eq_downtime_started (started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备停机记录';

CREATE TABLE IF NOT EXISTS eq_maintenance (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    maintenance_no      VARCHAR(64)     NOT NULL,
    equipment_id        BIGINT UNSIGNED NOT NULL,
    downtime_id         BIGINT UNSIGNED NULL,
    maintenance_type    VARCHAR(32)     NOT NULL,
    plan_start_time     DATETIME(3)     NULL,
    plan_end_time       DATETIME(3)     NULL,
    actual_start_time   DATETIME(3)     NULL,
    actual_end_time     DATETIME(3)     NULL,
    content             VARCHAR(500)    NULL,
    maintainer          VARCHAR(64)     NULL,
    checker             VARCHAR(64)     NULL,
    check_time          DATETIME(3)     NULL,
    check_result        VARCHAR(16)     NULL,
    cost_amount         DECIMAL(18,4)   NOT NULL DEFAULT 0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_maintenance_no (maintenance_no),
    KEY idx_eq_maintenance_equipment (equipment_id, status),
    KEY idx_eq_maintenance_downtime (downtime_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备维保工单';

CREATE TABLE IF NOT EXISTS eq_spare_part (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    part_code           VARCHAR(64)     NOT NULL,
    part_name           VARCHAR(128)    NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    spare_type          VARCHAR(32)     NOT NULL DEFAULT 'MECHANICAL',
    equipment_type      VARCHAR(64)     NULL,
    brand               VARCHAR(64)     NULL,
    supplier_id         BIGINT UNSIGNED NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_spare_part_code (part_code),
    UNIQUE KEY uk_eq_spare_part_material (material_id),
    KEY idx_eq_spare_part_type (spare_type),
    KEY idx_eq_spare_part_equipment_type (equipment_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备备件档案';

CREATE TABLE IF NOT EXISTS eq_spare_inbound (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    inbound_no          VARCHAR(64)     NOT NULL,
    inbound_date        DATE            NOT NULL,
    source_type         VARCHAR(32)     NOT NULL DEFAULT 'PURCHASE',
    supplier_id         BIGINT UNSIGNED NULL,
    source_no           VARCHAR(64)     NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_amount        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_spare_inbound_no (inbound_no),
    KEY idx_eq_spare_inbound_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件入库单';

CREATE TABLE IF NOT EXISTS eq_spare_inbound_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    inbound_id          BIGINT UNSIGNED NOT NULL,
    spare_part_id       BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    PRIMARY KEY (id),
    KEY idx_eq_spare_inbound_item_main (inbound_id),
    KEY idx_eq_spare_inbound_item_part (spare_part_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件入库明细';

CREATE TABLE IF NOT EXISTS eq_spare_issue (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    issue_no            VARCHAR(64)     NOT NULL,
    equipment_id        BIGINT UNSIGNED NOT NULL,
    maintenance_id      BIGINT UNSIGNED NULL,
    department_id       BIGINT UNSIGNED NULL,
    issue_date          DATE            NOT NULL,
    requester           VARCHAR(64)     NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_amount        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_eq_spare_issue_no (issue_no),
    KEY idx_eq_spare_issue_equipment (equipment_id),
    KEY idx_eq_spare_issue_maintenance (maintenance_id),
    KEY idx_eq_spare_issue_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件领用单';

CREATE TABLE IF NOT EXISTS eq_spare_issue_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    issue_id            BIGINT UNSIGNED NOT NULL,
    spare_part_id       BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    PRIMARY KEY (id),
    KEY idx_eq_spare_issue_item_main (issue_id),
    KEY idx_eq_spare_issue_item_part (spare_part_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备件领用明细';

INSERT INTO erp_material_category (category_code, category_name, level_no, status)
VALUES ('SPARE_PARTS', '设备备件', 1, 1)
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name), status = 1;

INSERT INTO eq_check_template
    (template_code, equipment_type, item_name, check_method, sort_no, status)
VALUES
    ('NTFT-ZT-0001', '组立设备', '移动夹', '目视/动作检查', 1, 1),
    ('NTFT-ZT-0001', '组立设备', '导引模', '目视/动作检查', 2, 1),
    ('NTFT-ZT-0001', '组立设备', '分脚山行片', '目视/动作检查', 3, 1),
    ('NTFT-ZT-0001', '组立设备', '选孔针', '目视/动作检查', 4, 1),
    ('NTFT-ZT-0001', '组立设备', '束腰轮', '目视/动作检查', 5, 1),
    ('NTFT-ZT-0001', '组立设备', '束模', '目视/动作检查', 6, 1),
    ('NTFT-ZT-0001', '组立设备', '封口针', '目视/动作检查', 7, 1),
    ('NTFT-ZT-0001', '组立设备', '组立模', '目视/动作检查', 8, 1),
    ('NTFT-ZT-0001', '组立设备', '胶粒检测', '功能检测', 9, 1),
    ('NTFT-ZT-0001', '组立设备', '良品检测', '功能检测', 10, 1),
    ('NTFT-ZT-0001', '组立设备', '芯包推送夹', '目视/动作检查', 11, 1),
    ('NTFT-TG-0001', '套管机', '光电检测', '功能检测', 1, 1),
    ('NTFT-TG-0001', '套管机', '退料夹', '目视/动作检查', 2, 1),
    ('NTFT-TG-0001', '套管机', '转向夹', '目视/动作检查', 3, 1),
    ('NTFT-TG-0001', '套管机', '分脚片', '目视/动作检查', 4, 1),
    ('NTFT-TG-0001', '套管机', '套管针', '目视/动作检查', 5, 1),
    ('NTFT-TG-0001', '套管机', '分料装置', '目视/动作检查', 6, 1),
    ('NTFT-TG-0001', '套管机', '束腰检测', '功能检测', 7, 1),
    ('NTFT-TG-0001', '套管机', '温度', '仪表读取', 8, 1),
    ('NTFT-TG-0001', '套管机', '刀片', '目视检查', 9, 1),
    ('NTFT-TG-0001', '套管机', '裸品检测', '功能检测', 10, 1),
    ('NTFT-DJ-0001', '钉卷机', '刺铆模', '目视检查', 1, 1),
    ('NTFT-DJ-0001', '钉卷机', '压力检测', '仪表读取', 2, 1),
    ('NTFT-DJ-0001', '钉卷机', '拉箔系统', '动作检查', 3, 1),
    ('NTFT-DJ-0001', '钉卷机', '引线定位系统', '动作检查', 4, 1),
    ('NTFT-DJ-0001', '钉卷机', '贴箔检测', '功能检测', 5, 1),
    ('NTFT-DJ-0001', '钉卷机', '卷针', '目视检查', 6, 1),
    ('NTFT-DJ-0001', '钉卷机', '剪刀切口', '目视检查', 7, 1),
    ('NTFT-DJ-0001', '钉卷机', '送箔台', '动作检查', 8, 1),
    ('NTFT-DJ-0001', '钉卷机', '挡箔片', '目视检查', 9, 1),
    ('NTFT-DJ-0001', '钉卷机', '上下纸槽压杆', '动作检查', 10, 1),
    ('NTFT-DJ-0001', '钉卷机', '拉纸夹', '动作检查', 11, 1),
    ('NTFT-DJ-0001', '钉卷机', '短路检测', '功能检测', 12, 1),
    ('NTFT-LH-0001', '老化柜', '短路检测', '功能检测', 1, 1),
    ('NTFT-LH-0001', '老化柜', '极性检测', '功能检测', 2, 1),
    ('NTFT-LH-0001', '老化柜', 'LC不良检测', '功能检测', 3, 1),
    ('NTFT-LH-0001', '老化柜', 'DF不良检测', '功能检测', 4, 1),
    ('NTFT-LH-0001', '老化柜', '开路检测', '功能检测', 5, 1),
    ('NTFT-LH-0001', '老化柜', '气缸动作', '动作检查', 6, 1),
    ('NTFT-BD-0001', '编带设备', '容量', '功能检测', 1, 1),
    ('NTFT-BD-0001', '编带设备', '编反', '目视检查', 2, 1),
    ('NTFT-CX-0001', '成型设备', '容量', '功能检测', 1, 1),
    ('NTFT-CX-0001', '成型设备', '成型模送料夹', '动作检查', 2, 1),
    ('NTFT-CX-0001', '成型设备', '第一夹检测装置', '功能检测', 3, 1),
    ('NTFT-CX-0001', '成型设备', '限高装置', '功能检测', 4, 1),
    ('NTFT-HJ-0001', '含浸机', '仪表状态', '仪表读取', 1, 1),
    ('NTFT-HJ-0001', '含浸机', '储液罐排放状况', '目视检查', 2, 1),
    ('NTFT-HJ-0001', '含浸机', '废气排放状态', '目视检查', 3, 1),
    ('NTFT-HJ-0001', '含浸机', '含浸缸密封状况', '目视检查', 4, 1),
    ('NTFT-HJ-0001', '含浸机', '油水分离器', '目视检查', 5, 1)
ON DUPLICATE KEY UPDATE
    equipment_type = VALUES(equipment_type),
    item_name = VALUES(item_name),
    check_method = VALUES(check_method),
    status = 1;
