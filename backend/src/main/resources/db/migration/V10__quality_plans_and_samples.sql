CREATE TABLE IF NOT EXISTS qc_plan (
    plan_id BIGINT NOT NULL AUTO_INCREMENT,
    plan_code VARCHAR(64) NOT NULL COMMENT '方案编码，同一方案不同版本共用',
    plan_name VARCHAR(128) NOT NULL,
    version_no INT NOT NULL DEFAULT 1,
    stage VARCHAR(8) NOT NULL COMMENT 'IQC/IPQC/FQC/OQC',
    material_code VARCHAR(64) NULL COMMENT '物料匹配条件，空表示通配',
    product_model VARCHAR(128) NULL COMMENT '产品型号匹配条件，空表示通配',
    supplier_code VARCHAR(64) NULL COMMENT '供应商匹配条件，空表示通配',
    customer_code VARCHAR(64) NULL COMMENT '客户匹配条件，空表示通配',
    process VARCHAR(64) NULL COMMENT '工序匹配条件，空表示通配',
    sample_plan VARCHAR(128) NULL COMMENT '抽样方案',
    aql_plan VARCHAR(64) NULL,
    frequency VARCHAR(64) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/RETIRED',
    is_current TINYINT NOT NULL DEFAULT 0 COMMENT '同一方案编码仅一个当前版本',
    effective_from DATE NULL,
    effective_to DATE NULL,
    created_by VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(32) NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500) NULL,
    PRIMARY KEY (plan_id),
    UNIQUE KEY uk_qc_plan_code_version (plan_code, version_no),
    KEY idx_qc_plan_match
        (stage, status, is_current, material_code, customer_code, supplier_code, process),
    KEY idx_qc_plan_effective (effective_from, effective_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='质检-检验方案版本';

CREATE TABLE IF NOT EXISTS qc_plan_item (
    plan_item_id BIGINT NOT NULL AUTO_INCREMENT,
    plan_id BIGINT NOT NULL,
    item_code VARCHAR(32) NOT NULL,
    item_name VARCHAR(100) NOT NULL,
    method_tool VARCHAR(100) NULL,
    standard_req VARCHAR(500) NULL,
    value_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/NUMERIC/BOOLEAN',
    lower_limit DECIMAL(18,6) NULL,
    upper_limit DECIMAL(18,6) NULL,
    target_value VARCHAR(64) NULL,
    unit VARCHAR(32) NULL,
    sample_count INT NOT NULL DEFAULT 0,
    judge_level VARCHAR(10) NOT NULL DEFAULT '主要项',
    aql_plan VARCHAR(64) NULL,
    frequency VARCHAR(64) NULL,
    sort_no INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    created_by VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(32) NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500) NULL,
    PRIMARY KEY (plan_item_id),
    KEY idx_qc_plan_item_plan (plan_id, status, is_deleted, sort_no),
    KEY idx_qc_plan_item_code (item_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='质检-方案检验项目';

CREATE TABLE IF NOT EXISTS qc_sample (
    sample_id BIGINT NOT NULL AUTO_INCREMENT,
    stage VARCHAR(8) NOT NULL,
    main_id BIGINT NOT NULL,
    inspection_item_id BIGINT NOT NULL,
    sample_no INT NOT NULL,
    measured_value VARCHAR(200) NULL,
    numeric_value DECIMAL(18,6) NULL,
    auto_result VARCHAR(4) NULL COMMENT 'OK/NG，数值项自动判定',
    manual_result VARCHAR(4) NULL,
    defect_code VARCHAR(10) NULL,
    defect_qty DECIMAL(18,4) NOT NULL DEFAULT 0,
    unit VARCHAR(32) NULL,
    measured_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(32) NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500) NULL,
    PRIMARY KEY (sample_id),
    UNIQUE KEY uk_qc_sample_item_no (stage, inspection_item_id, sample_no),
    KEY idx_qc_sample_main (stage, main_id, inspection_item_id, is_deleted),
    KEY idx_qc_sample_result (stage, auto_result, manual_result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='质检-多样品实测记录';

ALTER TABLE qc_iqc_main
    ADD COLUMN plan_id BIGINT NULL AFTER receipt_no,
    ADD COLUMN plan_code VARCHAR(64) NULL AFTER plan_id,
    ADD COLUMN plan_name VARCHAR(128) NULL AFTER plan_code,
    ADD COLUMN plan_version INT NULL AFTER plan_name,
    ADD KEY idx_iqc_plan (plan_id);

ALTER TABLE qc_ipqc_main
    ADD COLUMN plan_id BIGINT NULL AFTER work_main_no,
    ADD COLUMN plan_code VARCHAR(64) NULL AFTER plan_id,
    ADD COLUMN plan_name VARCHAR(128) NULL AFTER plan_code,
    ADD COLUMN plan_version INT NULL AFTER plan_name,
    ADD KEY idx_ipqc_plan (plan_id);

ALTER TABLE qc_fqc_main
    ADD COLUMN release_flag TINYINT NOT NULL DEFAULT 0 AFTER conclusion,
    ADD COLUMN plan_id BIGINT NULL AFTER work_main_no,
    ADD COLUMN plan_code VARCHAR(64) NULL AFTER plan_id,
    ADD COLUMN plan_name VARCHAR(128) NULL AFTER plan_code,
    ADD COLUMN plan_version INT NULL AFTER plan_name,
    ADD KEY idx_fqc_plan (plan_id);

ALTER TABLE qc_oqc_main
    ADD COLUMN release_flag TINYINT NOT NULL DEFAULT 0 AFTER conclusion,
    ADD COLUMN plan_id BIGINT NULL AFTER delivery_no,
    ADD COLUMN plan_code VARCHAR(64) NULL AFTER plan_id,
    ADD COLUMN plan_name VARCHAR(128) NULL AFTER plan_code,
    ADD COLUMN plan_version INT NULL AFTER plan_name,
    ADD KEY idx_oqc_plan (plan_id);

ALTER TABLE qc_iqc_item
    ADD COLUMN plan_item_id BIGINT NULL AFTER item_code,
    ADD COLUMN value_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' AFTER method_tool,
    ADD COLUMN lower_limit DECIMAL(18,6) NULL AFTER value_type,
    ADD COLUMN upper_limit DECIMAL(18,6) NULL AFTER lower_limit,
    ADD COLUMN target_value VARCHAR(64) NULL AFTER upper_limit,
    ADD COLUMN unit VARCHAR(32) NULL AFTER target_value,
    ADD COLUMN sample_count INT NOT NULL DEFAULT 0 AFTER unit;

ALTER TABLE qc_ipqc_item
    ADD COLUMN plan_item_id BIGINT NULL AFTER item_code,
    ADD COLUMN value_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' AFTER method_tool,
    ADD COLUMN lower_limit DECIMAL(18,6) NULL AFTER value_type,
    ADD COLUMN upper_limit DECIMAL(18,6) NULL AFTER lower_limit,
    ADD COLUMN target_value VARCHAR(64) NULL AFTER upper_limit,
    ADD COLUMN unit VARCHAR(32) NULL AFTER target_value,
    ADD COLUMN sample_count INT NOT NULL DEFAULT 0 AFTER unit;

ALTER TABLE qc_fqc_item
    ADD COLUMN plan_item_id BIGINT NULL AFTER item_code,
    ADD COLUMN value_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' AFTER method_tool,
    ADD COLUMN lower_limit DECIMAL(18,6) NULL AFTER value_type,
    ADD COLUMN upper_limit DECIMAL(18,6) NULL AFTER lower_limit,
    ADD COLUMN target_value VARCHAR(64) NULL AFTER upper_limit,
    ADD COLUMN unit VARCHAR(32) NULL AFTER target_value,
    ADD COLUMN sample_count INT NOT NULL DEFAULT 0 AFTER unit;

ALTER TABLE qc_oqc_item
    ADD COLUMN plan_item_id BIGINT NULL AFTER item_code,
    ADD COLUMN value_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' AFTER method_tool,
    ADD COLUMN lower_limit DECIMAL(18,6) NULL AFTER value_type,
    ADD COLUMN upper_limit DECIMAL(18,6) NULL AFTER lower_limit,
    ADD COLUMN target_value VARCHAR(64) NULL AFTER upper_limit,
    ADD COLUMN unit VARCHAR(32) NULL AFTER target_value,
    ADD COLUMN sample_count INT NOT NULL DEFAULT 0 AFTER unit;

INSERT IGNORE INTO qc_plan
    (plan_code, plan_name, version_no, stage, sample_plan, aql_plan, frequency,
     status, is_current, effective_from, created_by, remark)
VALUES
    ('IQC-DEFAULT', '来料通用检验方案', 1, 'IQC',
     '按物料类别执行抽样', 'GB/T 2828.1 一般Ⅱ级', '每批',
     'ACTIVE', 1, CURRENT_DATE, 'ADMIN', '系统兼容方案，可在方案管理中配置物料专用版本'),
    ('IPQC-DEFAULT', '制程通用巡检方案', 1, 'IPQC',
     '首件+过程巡检', '按工艺文件', '首件及巡检',
     'ACTIVE', 1, CURRENT_DATE, 'ADMIN', '系统兼容方案，可按工序建立专用方案'),
    ('FQC-DEFAULT', '成品通用检验方案', 1, 'FQC',
     '按成品批次抽样', 'AQL 0.65/1.0', '每批',
     'ACTIVE', 1, CURRENT_DATE, 'ADMIN', '系统兼容方案，可按产品型号建立专用版本'),
    ('OQC-DEFAULT', '出货通用检验方案', 1, 'OQC',
     '按出货批次抽箱', 'AQL 1.0', '每批',
     'ACTIVE', 1, CURRENT_DATE, 'ADMIN', '系统兼容方案，可按客户建立专用方案');

INSERT INTO qc_plan_item
    (plan_id, item_code, item_name, method_tool, standard_req, value_type,
     sample_count, judge_level, aql_plan, frequency, sort_no, status, created_by, remark)
SELECT p.plan_id, i.item_code, i.item_name, i.method_tool, i.standard_req, 'TEXT',
       0, i.judge_level, i.aql_plan, i.frequency, i.sort_no, 1, 'ADMIN', i.remark
FROM qc_plan p
JOIN bas_qc_item i ON i.stage = p.stage AND i.is_deleted = 0
WHERE p.version_no = 1
  AND p.plan_code IN ('IQC-DEFAULT', 'IPQC-DEFAULT', 'FQC-DEFAULT', 'OQC-DEFAULT')
  AND NOT EXISTS (
      SELECT 1
      FROM qc_plan_item pi
      WHERE pi.plan_id = p.plan_id
        AND pi.item_code = i.item_code
        AND pi.is_deleted = 0
  );
