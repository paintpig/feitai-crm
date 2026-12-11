CREATE TABLE IF NOT EXISTS erp_unit (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    unit_code           VARCHAR(32)     NOT NULL,
    unit_name           VARCHAR(64)     NOT NULL,
    decimal_scale       TINYINT         NOT NULL DEFAULT 4,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_unit_code (unit_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='计量单位';

CREATE TABLE IF NOT EXISTS erp_material_category (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    parent_id           BIGINT UNSIGNED NOT NULL DEFAULT 0,
    category_code       VARCHAR(64)     NOT NULL,
    category_name       VARCHAR(128)    NOT NULL,
    level_no            TINYINT         NOT NULL DEFAULT 1,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_category_code (category_code),
    KEY idx_erp_category_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料分类';

CREATE TABLE IF NOT EXISTS erp_material (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    material_code       VARCHAR(64)     NOT NULL,
    material_name       VARCHAR(128)    NOT NULL,
    specification       VARCHAR(255)    NULL,
    category_id         BIGINT UNSIGNED NULL,
    material_type       VARCHAR(24)     NOT NULL DEFAULT 'RAW'
                            COMMENT 'FINISHED/SEMI_FINISHED/RAW/AUXILIARY',
    unit_code           VARCHAR(32)     NOT NULL DEFAULT 'PCS',
    standard_cost       DECIMAL(18,4)   NOT NULL DEFAULT 0,
    sale_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    safety_stock        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_material_code (material_code),
    KEY idx_erp_material_name (material_name),
    KEY idx_erp_material_category (category_id),
    KEY idx_erp_material_type (material_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料主档';

CREATE TABLE IF NOT EXISTS erp_supplier (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    supplier_code       VARCHAR(64)     NOT NULL,
    supplier_name       VARCHAR(128)    NOT NULL,
    contact_name        VARCHAR(64)     NULL,
    mobile              VARCHAR(32)     NULL,
    email               VARCHAR(128)    NULL,
    address             VARCHAR(255)    NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_supplier_code (supplier_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商';

CREATE TABLE IF NOT EXISTS erp_customer (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    customer_code       VARCHAR(64)     NOT NULL,
    customer_name       VARCHAR(128)    NOT NULL,
    contact_name        VARCHAR(64)     NULL,
    mobile              VARCHAR(32)     NULL,
    email               VARCHAR(128)    NULL,
    address             VARCHAR(255)    NULL,
    credit_limit        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_customer_code (customer_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户';

CREATE TABLE IF NOT EXISTS erp_warehouse (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    warehouse_code      VARCHAR(64)     NOT NULL,
    warehouse_name      VARCHAR(128)    NOT NULL,
    manager_name        VARCHAR(64)     NULL,
    address             VARCHAR(255)    NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_warehouse_code (warehouse_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='仓库';

CREATE TABLE IF NOT EXISTS erp_location (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_code       VARCHAR(64)     NOT NULL,
    location_name       VARCHAR(128)    NOT NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_location (warehouse_id, location_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库位';

CREATE TABLE IF NOT EXISTS erp_workshop (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    workshop_code       VARCHAR(64)     NOT NULL,
    workshop_name       VARCHAR(128)    NOT NULL,
    org_id              BIGINT UNSIGNED NULL,
    manager_employee_id BIGINT UNSIGNED NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_workshop_code (workshop_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车间';

CREATE TABLE IF NOT EXISTS erp_production_line (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    line_code           VARCHAR(64)     NOT NULL,
    line_name           VARCHAR(128)    NOT NULL,
    workshop_id         BIGINT UNSIGNED NOT NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_line_code (line_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产线';

CREATE TABLE IF NOT EXISTS erp_process (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    process_code        VARCHAR(64)     NOT NULL,
    process_name        VARCHAR(128)    NOT NULL,
    standard_minutes    DECIMAL(12,2)   NOT NULL DEFAULT 0,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_process_code (process_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工序';

CREATE TABLE IF NOT EXISTS erp_equipment (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    equipment_code      VARCHAR(64)     NOT NULL,
    equipment_name      VARCHAR(128)    NOT NULL,
    workshop_id         BIGINT UNSIGNED NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_equipment_code (equipment_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备';

CREATE TABLE IF NOT EXISTS erp_shift (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    shift_code          VARCHAR(64)     NOT NULL,
    shift_name          VARCHAR(128)    NOT NULL,
    start_time          TIME            NOT NULL,
    end_time            TIME            NOT NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_shift_code (shift_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班次';

CREATE TABLE IF NOT EXISTS erp_bom (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    bom_code            VARCHAR(64)     NOT NULL,
    product_id          BIGINT UNSIGNED NOT NULL,
    version_no          VARCHAR(32)     NOT NULL DEFAULT 'V1.0',
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    effective_date      DATE            NULL,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_bom_code (bom_code),
    KEY idx_erp_bom_product (product_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料清单';

CREATE TABLE IF NOT EXISTS erp_bom_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    bom_id              BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    loss_rate           DECIMAL(8,4)    NOT NULL DEFAULT 0,
    sort_no             INT             NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_bom_item (bom_id, material_id),
    KEY idx_erp_bom_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料清单明细';

CREATE TABLE IF NOT EXISTS erp_route (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    route_code          VARCHAR(64)     NOT NULL,
    route_name          VARCHAR(128)    NOT NULL,
    product_id          BIGINT UNSIGNED NOT NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_route_code (route_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工艺路线';

CREATE TABLE IF NOT EXISTS erp_route_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    route_id            BIGINT UNSIGNED NOT NULL,
    process_id          BIGINT UNSIGNED NOT NULL,
    step_no             INT             NOT NULL,
    standard_minutes    DECIMAL(12,2)   NOT NULL DEFAULT 0,
    UNIQUE KEY uk_erp_route_step (route_id, step_no),
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工艺路线明细';

CREATE TABLE IF NOT EXISTS inv_stock (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity            DECIMAL(18,4)   NOT NULL DEFAULT 0,
    locked_quantity     DECIMAL(18,4)   NOT NULL DEFAULT 0,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inv_stock_key (material_id, warehouse_id, location_id, batch_no),
    KEY idx_inv_stock_warehouse (warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存余额';

CREATE TABLE IF NOT EXISTS inv_stock_log (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    biz_type            VARCHAR(32)     NOT NULL COMMENT 'PURCHASE_IN/MO_ISSUE/MO_FINISH/SALES_OUT/SALES_RETURN',
    biz_no              VARCHAR(64)     NOT NULL,
    biz_id              BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity_change     DECIMAL(18,4)   NOT NULL,
    balance_after       DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_inv_log_material (material_id, created_at),
    KEY idx_inv_log_document (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水';

CREATE TABLE IF NOT EXISTS pur_requisition (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    req_no              VARCHAR(64)     NOT NULL,
    applicant_id        BIGINT UNSIGNED NULL,
    required_date       DATE            NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_pur_req_no (req_no),
    KEY idx_pur_req_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购申请';

CREATE TABLE IF NOT EXISTS pur_requisition_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    requisition_id      BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    remark              VARCHAR(255)    NULL,
    PRIMARY KEY (id),
    KEY idx_pur_req_item_main (requisition_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购申请明细';

CREATE TABLE IF NOT EXISTS pur_order (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_no            VARCHAR(64)     NOT NULL,
    supplier_id         BIGINT UNSIGNED NOT NULL,
    order_date          DATE            NOT NULL,
    expected_date       DATE            NULL,
    status              VARCHAR(24)     NOT NULL DEFAULT 'APPROVED',
    total_amount        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_pur_order_no (order_no),
    KEY idx_pur_order_supplier (supplier_id),
    KEY idx_pur_order_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购订单';

CREATE TABLE IF NOT EXISTS pur_order_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_id            BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    received_quantity   DECIMAL(18,4)   NOT NULL DEFAULT 0,
    unit_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    amount              DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(255)    NULL,
    PRIMARY KEY (id),
    KEY idx_pur_order_item_main (order_id),
    KEY idx_pur_order_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购订单明细';

CREATE TABLE IF NOT EXISTS pur_receipt (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    receipt_no          VARCHAR(64)     NOT NULL,
    order_id            BIGINT UNSIGNED NOT NULL,
    supplier_id         BIGINT UNSIGNED NOT NULL,
    receipt_date        DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_pur_receipt_no (receipt_no),
    KEY idx_pur_receipt_order (order_id),
    KEY idx_pur_receipt_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购到货单';

CREATE TABLE IF NOT EXISTS pur_receipt_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    receipt_id          BIGINT UNSIGNED NOT NULL,
    order_item_id       BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_pur_receipt_item_main (receipt_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购到货明细';

CREATE TABLE IF NOT EXISTS pur_invoice (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    invoice_no          VARCHAR(64)     NOT NULL,
    supplier_id         BIGINT UNSIGNED NOT NULL,
    order_id            BIGINT UNSIGNED NULL,
    invoice_date        DATE            NOT NULL,
    amount              DECIMAL(18,4)   NOT NULL DEFAULT 0,
    tax_amount          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_pur_invoice_no (invoice_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购发票';

CREATE TABLE IF NOT EXISTS mo_work_order (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    work_order_no       VARCHAR(64)     NOT NULL,
    product_id          BIGINT UNSIGNED NOT NULL,
    bom_id              BIGINT UNSIGNED NOT NULL,
    planned_quantity    DECIMAL(18,4)   NOT NULL,
    completed_quantity  DECIMAL(18,4)   NOT NULL DEFAULT 0,
    start_date          DATE            NULL,
    due_date            DATE            NULL,
    priority            VARCHAR(16)     NOT NULL DEFAULT 'NORMAL',
    status              VARCHAR(24)     NOT NULL DEFAULT 'DRAFT',
    default_warehouse_id BIGINT UNSIGNED NOT NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_mo_work_order_no (work_order_no),
    KEY idx_mo_work_status (status),
    KEY idx_mo_work_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产工单';

CREATE TABLE IF NOT EXISTS mo_bom_snapshot (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    required_quantity   DECIMAL(18,4)   NOT NULL,
    issued_quantity     DECIMAL(18,4)   NOT NULL DEFAULT 0,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_mo_snapshot_material (work_order_id, material_id),
    KEY idx_mo_snapshot_main (work_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产BOM快照';

CREATE TABLE IF NOT EXISTS mo_issue (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    issue_no            VARCHAR(64)     NOT NULL,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    issue_date          DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'POSTED',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_mo_issue_no (issue_no),
    KEY idx_mo_issue_work (work_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产领料单';

CREATE TABLE IF NOT EXISTS mo_issue_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    issue_id            BIGINT UNSIGNED NOT NULL,
    snapshot_id         BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    KEY idx_mo_issue_item_main (issue_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产领料明细';

CREATE TABLE IF NOT EXISTS mo_process_report (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    process_name        VARCHAR(128)    NOT NULL,
    report_date         DATE            NOT NULL,
    good_quantity       DECIMAL(18,4)   NOT NULL,
    defect_quantity     DECIMAL(18,4)   NOT NULL DEFAULT 0,
    operator_employee_id BIGINT UNSIGNED NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_mo_report_work (work_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产报工';

CREATE TABLE IF NOT EXISTS mo_finish (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    finish_no           VARCHAR(64)     NOT NULL,
    work_order_id       BIGINT UNSIGNED NOT NULL,
    finish_date         DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    total_cost          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'POSTED',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_mo_finish_no (finish_no),
    KEY idx_mo_finish_work (work_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产完工入库';

CREATE TABLE IF NOT EXISTS mo_finish_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    finish_id           BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_mo_finish_item_main (finish_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='生产完工明细';

CREATE TABLE IF NOT EXISTS sal_order (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_no            VARCHAR(64)     NOT NULL,
    customer_id         BIGINT UNSIGNED NOT NULL,
    order_date          DATE            NOT NULL,
    delivery_date       DATE            NULL,
    status              VARCHAR(24)     NOT NULL DEFAULT 'APPROVED',
    total_amount        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sal_order_no (order_no),
    KEY idx_sal_order_customer (customer_id),
    KEY idx_sal_order_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单';

CREATE TABLE IF NOT EXISTS sal_order_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_id            BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    delivered_quantity  DECIMAL(18,4)   NOT NULL DEFAULT 0,
    unit_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    amount              DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(255)    NULL,
    PRIMARY KEY (id),
    KEY idx_sal_order_item_main (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单明细';

CREATE TABLE IF NOT EXISTS sal_delivery (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    delivery_no         VARCHAR(64)     NOT NULL,
    order_id            BIGINT UNSIGNED NOT NULL,
    customer_id         BIGINT UNSIGNED NOT NULL,
    delivery_date       DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sal_delivery_no (delivery_no),
    KEY idx_sal_delivery_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售出库单';

CREATE TABLE IF NOT EXISTS sal_delivery_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    delivery_id         BIGINT UNSIGNED NOT NULL,
    order_item_id       BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    returned_quantity   DECIMAL(18,4)   NOT NULL DEFAULT 0,
    unit_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    KEY idx_sal_delivery_item_main (delivery_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售出库明细';

CREATE TABLE IF NOT EXISTS sal_return (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    return_no           VARCHAR(64)     NOT NULL,
    delivery_id         BIGINT UNSIGNED NOT NULL,
    customer_id         BIGINT UNSIGNED NOT NULL,
    return_date         DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    reason              VARCHAR(500)    NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sal_return_no (return_no),
    KEY idx_sal_return_delivery (delivery_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售退货单';

CREATE TABLE IF NOT EXISTS sal_return_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    return_id           BIGINT UNSIGNED NOT NULL,
    delivery_item_id    BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_price          DECIMAL(18,4)   NOT NULL DEFAULT 0,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    KEY idx_sal_return_item_main (return_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售退货明细';

CREATE TABLE IF NOT EXISTS qc_inspection (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    inspection_no       VARCHAR(64)     NOT NULL,
    biz_type            VARCHAR(32)     NOT NULL,
    biz_id              BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    inspected_quantity  DECIMAL(18,4)   NOT NULL,
    qualified_quantity  DECIMAL(18,4)   NOT NULL,
    defect_quantity     DECIMAL(18,4)   NOT NULL DEFAULT 0,
    result              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    inspector_employee_id BIGINT UNSIGNED NULL,
    inspected_at        DATETIME        NULL,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_qc_inspection_no (inspection_no),
    KEY idx_qc_inspection_biz (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='质量检验';

INSERT IGNORE INTO erp_unit (unit_code, unit_name, decimal_scale) VALUES
('PCS', '个', 0),
('SET', '套', 0),
('KG', '千克', 4),
('L', '升', 4),
('M', '米', 2);
