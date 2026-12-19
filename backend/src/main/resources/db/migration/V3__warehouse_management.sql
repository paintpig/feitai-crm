ALTER TABLE inv_stock
    ADD COLUMN expire_date DATE NULL AFTER batch_no,
    ADD COLUMN received_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) AFTER expire_date,
    ADD KEY idx_inv_stock_fifo (warehouse_id, material_id, expire_date, received_at);

CREATE TABLE IF NOT EXISTS wh_stock_freeze (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    freeze_no           VARCHAR(64)     NOT NULL,
    stock_id            BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    freeze_type         VARCHAR(32)     NOT NULL,
    initial_quantity    DECIMAL(18,4)   NOT NULL,
    quantity            DECIMAL(18,4)   NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    source_no           VARCHAR(64)     NULL,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    released_by         BIGINT UNSIGNED NULL,
    released_at         DATETIME(3)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_freeze_no (freeze_no),
    KEY idx_wh_freeze_stock (stock_id, status),
    KEY idx_wh_freeze_warehouse (warehouse_id, location_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存冻结明细';

CREATE TABLE IF NOT EXISTS wh_transfer_main (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    transfer_no         VARCHAR(64)     NOT NULL,
    transfer_date       DATE            NOT NULL,
    from_warehouse_id   BIGINT UNSIGNED NOT NULL,
    to_warehouse_id     BIGINT UNSIGNED NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_quantity      DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    reversed_by         BIGINT UNSIGNED NULL,
    reversed_at         DATETIME(3)     NULL,
    reversal_reason     VARCHAR(500)    NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_transfer_no (transfer_no),
    KEY idx_wh_transfer_status (status, transfer_date),
    KEY idx_wh_transfer_warehouses (from_warehouse_id, to_warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存调拨单主表';

CREATE TABLE IF NOT EXISTS wh_transfer_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    transfer_id         BIGINT UNSIGNED NOT NULL,
    line_no             INT             NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    from_location_id    BIGINT UNSIGNED NOT NULL DEFAULT 0,
    to_location_id      BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_wh_transfer_item_main (transfer_id, line_no),
    KEY idx_wh_transfer_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存调拨明细';

CREATE TABLE IF NOT EXISTS wh_check_main (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    check_no            VARCHAR(64)     NOT NULL,
    check_date          DATE            NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_actual        DECIMAL(18,4)   NOT NULL DEFAULT 0,
    total_difference    DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    submitted_by        BIGINT UNSIGNED NULL,
    submitted_at        DATETIME(3)     NULL,
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_check_no (check_no),
    KEY idx_wh_check_status (status, check_date),
    KEY idx_wh_check_warehouse (warehouse_id, location_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存盘点单主表';

CREATE TABLE IF NOT EXISTS wh_check_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    check_id            BIGINT UNSIGNED NOT NULL,
    stock_id            BIGINT UNSIGNED NOT NULL,
    line_no             INT             NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    book_quantity       DECIMAL(18,4)   NOT NULL,
    actual_quantity     DECIMAL(18,4)   NULL,
    difference_quantity DECIMAL(18,4)   NOT NULL DEFAULT 0,
    result_type         VARCHAR(20)     NOT NULL DEFAULT 'MATCH',
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_check_stock (check_id, stock_id),
    KEY idx_wh_check_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存盘点明细';

CREATE TABLE IF NOT EXISTS wh_other_io_main (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    io_no               VARCHAR(64)     NOT NULL,
    io_type             VARCHAR(32)     NOT NULL,
    business_date       DATE            NOT NULL,
    source_no           VARCHAR(64)     NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_quantity      DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_other_io_no (io_no),
    KEY idx_wh_other_io_status (status, business_date),
    KEY idx_wh_other_io_type (io_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='其他出入库单主表';

CREATE TABLE IF NOT EXISTS wh_other_io_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    io_id               BIGINT UNSIGNED NOT NULL,
    line_no             INT             NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_wh_other_io_item_main (io_id, line_no),
    KEY idx_wh_other_io_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='其他出入库明细';

CREATE TABLE IF NOT EXISTS wh_adjust_main (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    adjust_no           VARCHAR(64)     NOT NULL,
    adjust_date         DATE            NOT NULL,
    source_check_id     BIGINT UNSIGNED NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    total_quantity      DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_by          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    posted_by           BIGINT UNSIGNED NULL,
    posted_at           DATETIME(3)     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_adjust_no (adjust_no),
    KEY idx_wh_adjust_status (status, adjust_date),
    KEY idx_wh_adjust_check (source_check_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存调整单主表';

CREATE TABLE IF NOT EXISTS wh_adjust_item (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    adjust_id           BIGINT UNSIGNED NOT NULL,
    line_no             INT             NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    warehouse_id        BIGINT UNSIGNED NOT NULL,
    location_id         BIGINT UNSIGNED NOT NULL DEFAULT 0,
    batch_no            VARCHAR(64)     NOT NULL DEFAULT '',
    quantity            DECIMAL(18,4)   NOT NULL,
    unit_cost           DECIMAL(18,4)   NOT NULL DEFAULT 0,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_wh_adjust_item_main (adjust_id, line_no),
    KEY idx_wh_adjust_item_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存调整明细';
