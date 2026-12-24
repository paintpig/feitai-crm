ALTER TABLE inv_stock
    ADD COLUMN quality_status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE'
        COMMENT 'PENDING/AVAILABLE/BLOCKED/REWORK/SCRAP' AFTER unit_cost,
    ADD COLUMN quality_reference_type VARCHAR(32) NULL
        COMMENT '质量门禁来源类型，如 PURCHASE_RECEIPT、MO_FINISH' AFTER quality_status,
    ADD COLUMN quality_reference_id BIGINT UNSIGNED NULL
        COMMENT '质量门禁来源单据ID' AFTER quality_reference_type,
    ADD COLUMN quality_updated_at DATETIME(3) NULL AFTER quality_reference_id,
    ADD KEY idx_inv_stock_quality (warehouse_id, material_id, quality_status),
    ADD KEY idx_inv_stock_quality_ref (quality_reference_type, quality_reference_id);

ALTER TABLE erp_warehouse
    ADD COLUMN zone_code VARCHAR(16) NULL COMMENT 'A-J库区代码' AFTER warehouse_code,
    ADD COLUMN zone_type VARCHAR(32) NOT NULL DEFAULT 'GENERAL'
        COMMENT 'RAW_MATERIAL/HAZARDOUS/WIP/FINISHED_GOODS/QUARANTINE/SPARE_PARTS/SLOW_MOVING/PPE/OFFICE/GENERAL'
        AFTER zone_code,
    ADD COLUMN storage_method VARCHAR(128) NULL AFTER address,
    ADD COLUMN allowed_materials VARCHAR(500) NULL COMMENT '允许存放物料说明' AFTER storage_method,
    ADD COLUMN temperature_min DECIMAL(6,2) NULL AFTER allowed_materials,
    ADD COLUMN temperature_max DECIMAL(6,2) NULL AFTER temperature_min,
    ADD COLUMN humidity_min DECIMAL(6,2) NULL AFTER temperature_max,
    ADD COLUMN humidity_max DECIMAL(6,2) NULL AFTER humidity_min,
    ADD COLUMN control_level VARCHAR(20) NOT NULL DEFAULT 'NORMAL'
        COMMENT 'NORMAL/CONTROLLED/STRICT' AFTER humidity_max,
    ADD COLUMN dual_lock_flag TINYINT NOT NULL DEFAULT 0 AFTER control_level,
    ADD COLUMN isolation_flag TINYINT NOT NULL DEFAULT 0 AFTER dual_lock_flag,
    ADD COLUMN inventory_cycle VARCHAR(20) NOT NULL DEFAULT 'MONTHLY'
        COMMENT 'DAILY/WEEKLY/MONTHLY/QUARTERLY' AFTER isolation_flag,
    ADD COLUMN fifo_policy VARCHAR(20) NOT NULL DEFAULT 'FIFO'
        COMMENT 'FIFO/FEFO' AFTER inventory_cycle,
    ADD COLUMN daily_ledger_flag TINYINT NOT NULL DEFAULT 0 AFTER fifo_policy,
    ADD COLUMN management_requirement VARCHAR(500) NULL AFTER daily_ledger_flag,
    ADD KEY idx_erp_warehouse_zone (zone_code, zone_type);

ALTER TABLE erp_location
    ADD COLUMN zone_code VARCHAR(16) NULL AFTER warehouse_id,
    ADD COLUMN aisle_no VARCHAR(16) NULL AFTER zone_code,
    ADD COLUMN rack_no VARCHAR(16) NULL AFTER aisle_no,
    ADD COLUMN level_no VARCHAR(16) NULL AFTER rack_no,
    ADD COLUMN bin_no VARCHAR(16) NULL AFTER level_no,
    ADD COLUMN control_level VARCHAR(20) NOT NULL DEFAULT 'NORMAL' AFTER bin_no,
    ADD COLUMN hazardous_flag TINYINT NOT NULL DEFAULT 0 AFTER control_level,
    ADD COLUMN isolation_flag TINYINT NOT NULL DEFAULT 0 AFTER hazardous_flag,
    ADD COLUMN lock_required_flag TINYINT NOT NULL DEFAULT 0 AFTER isolation_flag,
    ADD COLUMN temperature_min DECIMAL(6,2) NULL AFTER lock_required_flag,
    ADD COLUMN temperature_max DECIMAL(6,2) NULL AFTER temperature_min,
    ADD COLUMN humidity_min DECIMAL(6,2) NULL AFTER temperature_max,
    ADD COLUMN humidity_max DECIMAL(6,2) NULL AFTER humidity_min,
    ADD COLUMN capacity_quantity DECIMAL(18,4) NULL AFTER humidity_max,
    ADD COLUMN inventory_cycle VARCHAR(20) NULL AFTER capacity_quantity,
    ADD KEY idx_erp_location_zone (warehouse_id, zone_code, status),
    ADD KEY idx_erp_location_control (hazardous_flag, isolation_flag);

CREATE TABLE IF NOT EXISTS qc_stock_release (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    stage               VARCHAR(8)      NOT NULL,
    inspection_id       BIGINT UNSIGNED NOT NULL,
    action              VARCHAR(32)     NOT NULL,
    previous_status     VARCHAR(20)     NULL,
    released_status     VARCHAR(20)     NOT NULL,
    affected_stock_count INT            NOT NULL DEFAULT 0,
    operator_name       VARCHAR(64)     NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    remark              VARCHAR(500)    NULL,
    PRIMARY KEY (id),
    KEY idx_qc_stock_release_inspection (stage, inspection_id, created_at),
    KEY idx_qc_stock_release_status (released_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='质检放行与库存状态联动记录';

UPDATE erp_warehouse
SET zone_code = UPPER(SUBSTRING(warehouse_code, 4)),
    zone_type = CASE UPPER(SUBSTRING(warehouse_code, 4))
        WHEN 'A' THEN 'RAW_MATERIAL'
        WHEN 'B' THEN 'RAW_MATERIAL'
        WHEN 'C' THEN 'HAZARDOUS'
        WHEN 'D' THEN 'WIP'
        WHEN 'E' THEN 'FINISHED_GOODS'
        WHEN 'F' THEN 'QUARANTINE'
        WHEN 'G' THEN 'SPARE_PARTS'
        WHEN 'H' THEN 'SLOW_MOVING'
        WHEN 'I' THEN 'PPE'
        WHEN 'J' THEN 'OFFICE'
        ELSE 'GENERAL'
    END
WHERE warehouse_code LIKE 'WH-_';

UPDATE erp_location l
JOIN erp_warehouse w ON w.id = l.warehouse_id
SET l.zone_code = w.zone_code,
    l.control_level = w.control_level,
    l.hazardous_flag = CASE WHEN w.zone_type = 'HAZARDOUS' THEN 1 ELSE 0 END,
    l.isolation_flag = CASE
        WHEN w.zone_type IN ('HAZARDOUS', 'QUARANTINE') THEN 1 ELSE 0
    END,
    l.lock_required_flag = CASE
        WHEN w.zone_type IN ('HAZARDOUS', 'QUARANTINE') THEN 1 ELSE 0
    END,
    l.temperature_min = w.temperature_min,
    l.temperature_max = w.temperature_max,
    l.humidity_min = w.humidity_min,
    l.humidity_max = w.humidity_max,
    l.inventory_cycle = w.inventory_cycle
WHERE l.zone_code IS NULL;

INSERT IGNORE INTO erp_warehouse
    (warehouse_code, zone_code, warehouse_name, zone_type, manager_name, address,
     storage_method, allowed_materials, temperature_min, temperature_max,
     humidity_min, humidity_max, control_level, dual_lock_flag, isolation_flag,
     inventory_cycle, fifo_policy, daily_ledger_flag, management_requirement, status)
VALUES
    ('WH-A', 'A', '原材料恒温仓1', 'RAW_MATERIAL', NULL, '厂区A区',
     '高位货架、防潮', '阳极箔、阴极箔、电解纸', 0, 35, 0, 70,
     'CONTROLLED', 0, 0, 'MONTHLY', 'FIFO', 0, '先进先出，按月盘点', 1),
    ('WH-B', 'B', '原材料恒温仓2', 'RAW_MATERIAL', NULL, '厂区B区',
     '高位货架、防潮', '引线、胶塞、铝壳、套管', 0, 30, 0, 70,
     'CONTROLLED', 0, 0, 'MONTHLY', 'FIFO', 0, '先进先出，按月盘点', 1),
    ('WH-C', 'C', '危化品仓', 'HAZARDOUS', NULL, '厂区C区',
     '防泄漏托盘、通风系统、隔离隔断', '电解液、酸碱试剂、乙醇、各类助剂',
     0, 30, 0, 70, 'STRICT', 1, 1, 'DAILY', 'FIFO', 1,
     '双人双锁，分区酸碱隔离，限量领用，危废单独存放，每日领用台账', 1),
    ('WH-D', 'D', '车间中转仓', 'WIP', NULL, '生产车间',
     '分格批次栈板、周转箱', '卷绕芯包、浸渍半成品、老化前后在制品',
     NULL, NULL, NULL, NULL, 'CONTROLLED', 0, 0, 'DAILY', 'FIFO', 0,
     '按工单分区，流转单绑定', 1),
    ('WH-E', 'E', '成品仓', 'FINISHED_GOODS', NULL, '厂区E区',
     '高位货架、栈板堆放区、周转箱', '合格成品、待出货货品、客户备货',
     0, 35, 0, 70, 'CONTROLLED', 0, 0, 'MONTHLY', 'FEFO', 0,
     '按客户/产品型号分通道，出货先进先出', 1),
    ('WH-F', 'F', '不良品隔离仓', 'QUARANTINE', NULL, '厂区F区',
     '隔离货架、分类废料箱', '返工半成品、质检不良品、客户投诉退回品、报废物料',
     NULL, NULL, NULL, NULL, 'STRICT', 0, 1, 'MONTHLY', 'FIFO', 0,
     '上锁隔离，返工品单独建台账，危废定期合规清运', 1),
    ('WH-G', 'G', '配件仓', 'SPARE_PARTS', NULL, '厂区G区',
     '分层零件柜、量具柜、模具专用存放架', '设备配件、模具夹具、校验量具',
     NULL, NULL, NULL, NULL, 'NORMAL', 0, 0, 'MONTHLY', 'FIFO', 0,
     '易损件设置最低库存，模具使用登记，量具定期校验', 1),
    ('WH-H', 'H', '呆滞物料仓', 'SLOW_MOVING', NULL, '厂区H区',
     '独立隔离货架', '6个月以上未领用原料、滞销成品',
     NULL, NULL, NULL, NULL, 'CONTROLLED', 0, 1, 'MONTHLY', 'FIFO', 0,
     '按月统计呆滞数据，定期评审退换货、折价处理或报废', 1),
    ('WH-I', 'I', '劳保用品仓', 'PPE', NULL, '厂区I区',
     '高位货架、防潮', '手套、口罩、耳塞、清洁剂',
     NULL, NULL, 0, 70, 'NORMAL', 0, 0, 'MONTHLY', 'FIFO', 0,
     '领用登记', 1),
    ('WH-J', 'J', '办公用品仓', 'OFFICE', NULL, '厂区J区',
     '高位货架、防潮', '文具、A4纸',
     NULL, NULL, 0, 70, 'NORMAL', 0, 0, 'MONTHLY', 'FIFO', 0,
     '领用登记', 1);
