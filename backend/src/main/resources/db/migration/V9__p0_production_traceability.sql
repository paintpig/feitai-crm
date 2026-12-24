-- P0 production route, WIP reporting and lot traceability.

ALTER TABLE erp_route
    ADD COLUMN version_no VARCHAR(32) NOT NULL DEFAULT 'V1.0' AFTER product_id,
    ADD COLUMN effective_date DATE NULL AFTER version_no,
    ADD COLUMN expiry_date DATE NULL AFTER effective_date,
    ADD COLUMN workshop_id BIGINT UNSIGNED NULL AFTER expiry_date,
    ADD COLUMN line_id BIGINT UNSIGNED NULL AFTER workshop_id,
    ADD COLUMN remark VARCHAR(500) NULL AFTER status;

ALTER TABLE erp_route
    DROP INDEX uk_erp_route_code,
    ADD UNIQUE KEY uk_erp_route_code_version (route_code, version_no);

ALTER TABLE erp_route_item
    ADD COLUMN process_code VARCHAR(64) NOT NULL DEFAULT '' AFTER process_id,
    ADD COLUMN process_name VARCHAR(128) NOT NULL DEFAULT '' AFTER process_code,
    ADD COLUMN is_key_step TINYINT NOT NULL DEFAULT 0 AFTER standard_minutes,
    ADD COLUMN is_qc_step TINYINT NOT NULL DEFAULT 0 AFTER is_key_step,
    ADD COLUMN equipment_type VARCHAR(64) NULL AFTER is_qc_step,
    ADD COLUMN standard_parameters VARCHAR(1000) NULL AFTER equipment_type,
    ADD COLUMN remark VARCHAR(500) NULL AFTER standard_parameters;

UPDATE erp_route_item ri
JOIN erp_process p ON p.id = ri.process_id
SET ri.process_code = p.process_code,
    ri.process_name = p.process_name
WHERE ri.process_code = '';

ALTER TABLE mo_work_order
    ADD COLUMN production_batch_no VARCHAR(64) NULL AFTER work_order_no,
    ADD COLUMN source_order_id BIGINT UNSIGNED NULL AFTER production_batch_no,
    ADD COLUMN source_order_item_id BIGINT UNSIGNED NULL AFTER source_order_id,
    ADD COLUMN route_id BIGINT UNSIGNED NULL AFTER bom_id,
    ADD COLUMN route_version VARCHAR(32) NULL AFTER route_id,
    ADD COLUMN workshop_id BIGINT UNSIGNED NULL AFTER route_version,
    ADD COLUMN line_id BIGINT UNSIGNED NULL AFTER workshop_id,
    ADD COLUMN shift_id BIGINT UNSIGNED NULL AFTER line_id;

UPDATE mo_work_order
SET production_batch_no = CONCAT('PB-LEGACY-', id)
WHERE production_batch_no IS NULL OR production_batch_no = '';

ALTER TABLE mo_work_order
    MODIFY COLUMN production_batch_no VARCHAR(64) NOT NULL,
    ADD UNIQUE KEY uk_mo_work_production_batch (production_batch_no),
    ADD KEY idx_mo_work_source_order (source_order_id),
    ADD KEY idx_mo_work_route (route_id, route_version);

CREATE TABLE IF NOT EXISTS mo_work_order_route (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    route_id            BIGINT UNSIGNED NULL,
    route_item_id       BIGINT UNSIGNED NULL,
    step_no             INT             NOT NULL,
    process_id          BIGINT UNSIGNED NULL,
    process_code        VARCHAR(64)     NOT NULL DEFAULT '',
    process_name        VARCHAR(128)    NOT NULL,
    standard_minutes    DECIMAL(12,2)   NOT NULL DEFAULT 0,
    is_key_step         TINYINT         NOT NULL DEFAULT 0,
    is_qc_step          TINYINT         NOT NULL DEFAULT 0,
    equipment_type      VARCHAR(64)     NULL,
    standard_parameters VARCHAR(1000)   NULL,
    remark              VARCHAR(500)    NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_mo_route_step (work_order_id, step_no),
    KEY idx_mo_route_item (route_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单工艺路线快照';

ALTER TABLE mo_process_report
    ADD COLUMN route_item_id BIGINT UNSIGNED NULL AFTER work_order_id,
    ADD COLUMN step_no INT NULL AFTER route_item_id,
    ADD COLUMN process_code VARCHAR(64) NULL AFTER step_no,
    ADD COLUMN input_quantity DECIMAL(18,4) NOT NULL DEFAULT 0 AFTER report_date,
    ADD COLUMN rework_quantity DECIMAL(18,4) NOT NULL DEFAULT 0 AFTER defect_quantity,
    ADD COLUMN scrap_quantity DECIMAL(18,4) NOT NULL DEFAULT 0 AFTER rework_quantity,
    ADD COLUMN equipment_id BIGINT UNSIGNED NULL AFTER operator_employee_id,
    ADD COLUMN workstation VARCHAR(128) NULL AFTER equipment_id,
    ADD COLUMN shift_id BIGINT UNSIGNED NULL AFTER workstation,
    ADD COLUMN started_at DATETIME(3) NULL AFTER shift_id,
    ADD COLUMN ended_at DATETIME(3) NULL AFTER started_at,
    ADD KEY idx_mo_report_route_step (work_order_id, step_no);

CREATE TABLE IF NOT EXISTS mo_issue_lot (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    issue_item_id       BIGINT UNSIGNED NOT NULL,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    stock_id            BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_mo_issue_lot_item (issue_item_id),
    KEY idx_mo_issue_lot_work (work_order_id),
    KEY idx_mo_issue_lot_material_batch (material_id, batch_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产领料实际批次明细';

ALTER TABLE mo_finish
    ADD COLUMN production_batch_no VARCHAR(64) NULL AFTER work_order_id,
    ADD KEY idx_mo_finish_production_batch (production_batch_no),
    ADD KEY idx_mo_finish_stock_batch (batch_no);

UPDATE mo_finish f
JOIN mo_work_order w ON w.id = f.work_order_id
SET f.production_batch_no = w.production_batch_no
WHERE f.production_batch_no IS NULL OR f.production_batch_no = '';
