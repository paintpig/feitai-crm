ALTER TABLE erp_material
    ADD COLUMN brand VARCHAR(64) NULL AFTER specification,
    ADD COLUMN series_code VARCHAR(16) NULL AFTER brand,
    ADD COLUMN product_series VARCHAR(64) NULL AFTER series_code,
    ADD COLUMN capacitance_code VARCHAR(16) NULL AFTER product_series,
    ADD COLUMN nominal_capacitance DECIMAL(18,4) NULL AFTER capacitance_code,
    ADD COLUMN capacitance_tolerance VARCHAR(32) NULL AFTER nominal_capacitance,
    ADD COLUMN tolerance_code VARCHAR(8) NULL AFTER capacitance_tolerance,
    ADD COLUMN voltage_code VARCHAR(16) NULL AFTER tolerance_code,
    ADD COLUMN rated_voltage DECIMAL(18,4) NULL AFTER voltage_code,
    ADD COLUMN diameter_mm DECIMAL(10,2) NULL AFTER rated_voltage,
    ADD COLUMN height_mm DECIMAL(10,2) NULL AFTER diameter_mm,
    ADD COLUMN case_size_code VARCHAR(16) NULL AFTER height_mm,
    ADD COLUMN lead_type VARCHAR(32) NULL AFTER case_size_code,
    ADD COLUMN cp_wire_diameter_mm DECIMAL(10,3) NULL AFTER lead_type,
    ADD COLUMN forming_method VARCHAR(32) NULL AFTER cp_wire_diameter_mm,
    ADD COLUMN forming_size VARCHAR(32) NULL AFTER forming_method,
    ADD COLUMN seal_material VARCHAR(64) NULL AFTER forming_size,
    ADD COLUMN cover_material VARCHAR(64) NULL AFTER seal_material,
    ADD COLUMN sleeve_material VARCHAR(64) NULL AFTER cover_material,
    ADD COLUMN sleeve_color VARCHAR(32) NULL AFTER sleeve_material,
    ADD COLUMN print_color VARCHAR(32) NULL AFTER sleeve_color,
    ADD COLUMN brand_code VARCHAR(16) NULL AFTER print_color,
    ADD COLUMN special_code VARCHAR(32) NULL AFTER brand_code,
    ADD COLUMN test_frequency_hz DECIMAL(18,2) NULL AFTER special_code,
    ADD COLUMN package_spec VARCHAR(128) NULL AFTER test_frequency_hz,
    ADD KEY idx_erp_material_brand (brand),
    ADD KEY idx_erp_material_series (product_series);

CREATE TABLE IF NOT EXISTS erp_customer_material (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    customer_id         BIGINT UNSIGNED NOT NULL,
    material_id         BIGINT UNSIGNED NOT NULL,
    customer_part_no    VARCHAR(64)     NOT NULL,
    customer_product_name VARCHAR(128)  NULL,
    customer_spec       VARCHAR(255)    NULL,
    status              TINYINT         NOT NULL DEFAULT 1,
    remark              VARCHAR(500)    NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_erp_customer_material_no (customer_id, customer_part_no),
    KEY idx_erp_customer_material_material (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户料号与内部电容器产品映射';

ALTER TABLE erp_bom
    ADD COLUMN base_output_quantity DECIMAL(18,4) NOT NULL DEFAULT 1 AFTER effective_date,
    ADD COLUMN process_spec VARCHAR(500) NULL AFTER base_output_quantity,
    ADD COLUMN special_requirement VARCHAR(1000) NULL AFTER process_spec;

ALTER TABLE erp_bom_item
    ADD COLUMN item_role VARCHAR(32) NOT NULL DEFAULT 'COMPONENT' AFTER material_id,
    ADD COLUMN substitute_group VARCHAR(64) NULL AFTER item_role,
    ADD COLUMN primary_flag TINYINT NOT NULL DEFAULT 1 AFTER substitute_group,
    ADD COLUMN material_spec_constraint VARCHAR(255) NULL AFTER primary_flag,
    ADD COLUMN process_params VARCHAR(500) NULL AFTER material_spec_constraint,
    ADD COLUMN remark VARCHAR(500) NULL AFTER process_params,
    DROP INDEX uk_erp_bom_item,
    ADD KEY idx_erp_bom_item_substitute (bom_id, substitute_group),
    ADD KEY idx_erp_bom_item_role (bom_id, item_role);
