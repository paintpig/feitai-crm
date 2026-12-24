CREATE TABLE IF NOT EXISTS erp_material_category_legacy_backup
LIKE erp_material_category;
INSERT IGNORE INTO erp_material_category_legacy_backup
SELECT * FROM erp_material_category;

CREATE TABLE IF NOT EXISTS erp_material_legacy_backup
LIKE erp_material;
INSERT IGNORE INTO erp_material_legacy_backup
SELECT * FROM erp_material;

CREATE TABLE IF NOT EXISTS base_unit (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    unit_code   VARCHAR(32)     NOT NULL COMMENT '单位编码，如PCS、KG、M',
    unit_name   VARCHAR(64)     NOT NULL COMMENT '单位名称',
    remark      VARCHAR(255)    DEFAULT '' COMMENT '备注',
    status      TINYINT         DEFAULT 1 COMMENT '状态1启用0停用',
    created_by  VARCHAR(64)     DEFAULT NULL,
    created_at  DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by  VARCHAR(64)     DEFAULT NULL,
    updated_at  DATETIME        DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted  TINYINT         DEFAULT 0 COMMENT '0未删1已删',
    UNIQUE KEY uk_unit_code (unit_code, is_deleted),
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='计量单位主数据';

INSERT IGNORE INTO base_unit
    (id, unit_code, unit_name, remark, status, created_at, updated_at, is_deleted)
SELECT id, UPPER(unit_code), unit_name, '', status, created_at, updated_at, 0
FROM erp_unit;

INSERT IGNORE INTO base_unit(unit_code, unit_name, remark) VALUES
    ('PCS', '只', '成品、铝壳、胶塞'),
    ('KG', '千克', '电解液、化学品'),
    ('SQM', '平方米', '铝箔、电解纸'),
    ('PC', '支', '引线'),
    ('ROLL', '卷', '卷材'),
    ('SET', '套', '套件');

CREATE TABLE IF NOT EXISTS bas_material_category (
    cat_id      TINYINT      NOT NULL AUTO_INCREMENT COMMENT '大类ID',
    cat_code    VARCHAR(4)   NOT NULL COMMENT '大类码 01主材 02辅材 03包装 04设备备件 05治具量具 06劳保办公 99成品',
    cat_name    VARCHAR(30)  NOT NULL COMMENT '大类名称',
    default_wh  VARCHAR(10)  NULL COMMENT '默认库区 A/B/C/D/E/F/G/H/I/J',
    remark      VARCHAR(200) NULL COMMENT '管控备注',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用0停用',
    is_deleted  TINYINT      NOT NULL DEFAULT 0 COMMENT '0未删1已删',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (cat_id),
    UNIQUE KEY uk_catcode (cat_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料【一级】大类';

CREATE TABLE IF NOT EXISTS bas_material_subcategory (
    sub_id      TINYINT      NOT NULL AUTO_INCREMENT COMMENT '中类ID',
    sub_code    VARCHAR(6)   NOT NULL COMMENT '中类编码 例:01-01',
    cat_code    VARCHAR(4)   NOT NULL COMMENT '归属一级大类编码',
    sub_name    VARCHAR(40)  NOT NULL COMMENT '中类名称',
    mat_flag    VARCHAR(2)   NULL COMMENT '物料标识符 1阳极箔,2阴极箔,3电解纸,4引线,5电解液,6铝壳,7胶塞,8套管,9导箔条,A盖板,B垫片,C铝华司',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用0停用',
    is_deleted  TINYINT      NOT NULL DEFAULT 0 COMMENT '0未删1已删',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (sub_id),
    UNIQUE KEY uk_subcode (sub_code),
    KEY idx_catcode (cat_code),
    CONSTRAINT fk_material_subcategory_category
        FOREIGN KEY (cat_code) REFERENCES bas_material_category (cat_code)
        ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料【二级】中类';

CREATE TABLE IF NOT EXISTS bas_material_thirdcat (
    third_id    INT          NOT NULL AUTO_INCREMENT COMMENT '三级小类ID',
    third_code  VARCHAR(10)  NOT NULL COMMENT '三级编码 例:01-01-01',
    sub_code    VARCHAR(6)   NOT NULL COMMENT '归属二级中类编码',
    third_name  VARCHAR(60)  NOT NULL COMMENT '三级小类名称',
    remark      VARCHAR(200) NULL COMMENT '备注说明',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用0停用',
    is_deleted  TINYINT      NOT NULL DEFAULT 0 COMMENT '0未删1已删',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (third_id),
    UNIQUE KEY uk_thirdcode (third_code),
    KEY idx_subcode (sub_code),
    CONSTRAINT fk_material_thirdcat_subcategory
        FOREIGN KEY (sub_code) REFERENCES bas_material_subcategory (sub_code)
        ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料【三级】小类（细分）';

CREATE TABLE IF NOT EXISTS md_material (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '物料内码ID',
    part_no         VARCHAR(64)     NOT NULL COMMENT '完整料号，唯一业务料号',
    part_name       VARCHAR(100)    NOT NULL COMMENT '物料名称',
    mat_flag        CHAR(1)         NOT NULL COMMENT '物料标识符首字符；成品固定写F',
    material_kind   TINYINT         NOT NULL DEFAULT 1 COMMENT '1原材料 2成品 3半成品',
    cat_code        VARCHAR(4)      NOT NULL COMMENT '一级大类编码',
    sub_id          TINYINT         NOT NULL COMMENT '二级中类ID',
    third_code      VARCHAR(10)     NULL COMMENT '三级小类编码',
    spec_text       VARCHAR(120)    NULL COMMENT '物料对外简短展示名称',
    unit_id         BIGINT UNSIGNED NOT NULL COMMENT '主计量单位ID',
    safe_stock      DECIMAL(14,4)   NOT NULL DEFAULT 0 COMMENT '安全库存，MRP运算使用',
    parse_json      JSON            NULL COMMENT '料号解析JSON，程序自动生成，禁止人工修改',
    ext_json        JSON            NULL COMMENT '业务扩展属性JSON，工程部维护',
    supplier_code   VARCHAR(20)     NULL COMMENT '默认供应商简码',
    is_bom_use      TINYINT         NOT NULL DEFAULT 1 COMMENT '1允许BOM选用；0备件/劳保不允许',
    is_danger       TINYINT         NOT NULL DEFAULT 0 COMMENT '0普通 1危化品',
    is_valuable     TINYINT         NOT NULL DEFAULT 0 COMMENT '0普通 1贵重物料',
    is_valid        TINYINT         NOT NULL DEFAULT 1 COMMENT '1有效启用 0停用作废',
    created_by      VARCHAR(64)     NULL,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '档案创建时间',
    updated_by      VARCHAR(64)     NULL,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '档案更新时间',
    is_deleted      TINYINT         NOT NULL DEFAULT 0,
    remark          VARCHAR(255)    NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_partno (part_no, is_deleted),
    KEY idx_matflag (mat_flag),
    KEY idx_materialkind (material_kind),
    KEY idx_cat (cat_code),
    KEY idx_sub (sub_id),
    KEY idx_third (third_code),
    KEY idx_supplier (supplier_code),
    KEY idx_unit (unit_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料主档案md_material';

INSERT IGNORE INTO bas_material_category
    (cat_code, cat_name, default_wh, remark, status, is_deleted)
SELECT UPPER(category_code), category_name, default_warehouse_zone,
       remark, status, 0
FROM erp_material_category_legacy_backup
WHERE level_no = 1
  AND UPPER(category_code) REGEXP '^[0-9]{2}$';

INSERT IGNORE INTO bas_material_subcategory
    (sub_code, cat_code, sub_name, mat_flag, status, is_deleted)
SELECT UPPER(child.category_code), UPPER(parent.category_code),
       child.category_name, child.mat_flag, child.status, 0
FROM erp_material_category_legacy_backup child
JOIN erp_material_category_legacy_backup parent
  ON parent.id = child.parent_id
WHERE child.level_no = 2
  AND UPPER(child.category_code) REGEXP '^[0-9]{2}-[0-9A-C]{2}$'
  AND UPPER(parent.category_code) REGEXP '^[0-9]{2}$';

INSERT IGNORE INTO bas_material_thirdcat
    (third_code, sub_code, third_name, remark, status, is_deleted)
SELECT UPPER(child.category_code), UPPER(parent.category_code),
       child.category_name, child.remark, child.status, 0
FROM erp_material_category_legacy_backup child
JOIN erp_material_category_legacy_backup parent
  ON parent.id = child.parent_id
WHERE child.level_no = 3
  AND UPPER(child.category_code) REGEXP '^[0-9]{2}-[0-9A-C]{2}-[0-9]{2}$'
  AND UPPER(parent.category_code) REGEXP '^[0-9]{2}-[0-9A-C]{2}$';

INSERT IGNORE INTO md_material
    (id, part_no, part_name, mat_flag, material_kind, cat_code, sub_id, third_code,
     spec_text, unit_id, safe_stock, parse_json, ext_json, supplier_code,
     is_bom_use, is_danger, is_valuable, is_valid, created_at, updated_at,
     is_deleted, remark)
SELECT legacy.id,
       UPPER(TRIM(legacy.material_code)),
       legacy.material_name,
       CASE
           WHEN legacy.material_type = 'FINISHED' THEN 'F'
           ELSE COALESCE(NULLIF(LEFT(UPPER(TRIM(legacy.material_code)), 1), ''), 'X')
       END,
       CASE legacy.material_type
           WHEN 'FINISHED' THEN 2
           WHEN 'SEMI_FINISHED' THEN 3
           ELSE 1
       END,
       category_sub.cat_code,
       category_sub.sub_id,
       CASE
           WHEN legacy_category.level_no = 3
                AND UPPER(legacy_category.category_code) REGEXP '^[0-9]{2}-[0-9A-C]{2}-[0-9]{2}$'
               THEN UPPER(legacy_category.category_code)
           ELSE NULL
       END,
       legacy.specification,
       unit.id,
       legacy.safety_stock,
       JSON_OBJECT(
           'mat_flag',
           CASE
               WHEN legacy.material_type = 'FINISHED' THEN 'F'
               ELSE COALESCE(NULLIF(LEFT(UPPER(TRIM(legacy.material_code)), 1), ''), 'X')
           END,
           'part_no', UPPER(TRIM(legacy.material_code)),
           'material_type', legacy.material_type),
       JSON_OBJECT(
           'specification', legacy.specification,
           'brand', legacy.brand,
           'series_code', legacy.series_code,
           'product_series', legacy.product_series,
           'capacitance_code', legacy.capacitance_code,
           'nominal_capacitance', legacy.nominal_capacitance,
           'capacitance_tolerance', legacy.capacitance_tolerance,
           'tolerance_code', legacy.tolerance_code,
           'voltage_code', legacy.voltage_code,
           'rated_voltage', legacy.rated_voltage,
           'diameter_mm', legacy.diameter_mm,
           'height_mm', legacy.height_mm,
           'case_size_code', legacy.case_size_code,
           'lead_type', legacy.lead_type,
           'cp_wire_diameter_mm', legacy.cp_wire_diameter_mm,
           'forming_method', legacy.forming_method,
           'forming_size', legacy.forming_size,
           'seal_material', legacy.seal_material,
           'cover_material', legacy.cover_material,
           'sleeve_material', legacy.sleeve_material,
           'sleeve_color', legacy.sleeve_color,
           'print_color', legacy.print_color,
           'brand_code', legacy.brand_code,
           'special_code', legacy.special_code,
           'test_frequency_hz', legacy.test_frequency_hz,
           'package_spec', legacy.package_spec,
           'standard_cost', legacy.standard_cost,
           'sale_price', legacy.sale_price,
           'material_type', legacy.material_type,
           'unit_code', UPPER(legacy.unit_code)),
       NULL,
       IF(category_sub.cat_code IN ('04', '05', '06')
          OR legacy.material_type = 'AUXILIARY', 0, 1),
       IF(category_sub.cat_code = '02'
          OR category_sub.sub_code = '01-05', 1, 0),
       IF(category_sub.sub_code = '01-01', 1, 0),
       legacy.status,
       legacy.created_at,
       legacy.updated_at,
       legacy.deleted,
       legacy.remark
FROM erp_material_legacy_backup legacy
LEFT JOIN erp_material_category_legacy_backup legacy_category
       ON legacy_category.id = legacy.category_id
LEFT JOIN bas_material_subcategory category_sub
       ON category_sub.sub_code = CASE
           WHEN legacy_category.level_no = 3
               THEN LEFT(UPPER(legacy_category.category_code), 5)
           WHEN legacy_category.level_no = 2
               THEN UPPER(legacy_category.category_code)
           ELSE NULL
       END
      AND category_sub.is_deleted = 0
JOIN base_unit unit
  ON unit.unit_code = UPPER(legacy.unit_code)
 AND unit.is_deleted = 0
WHERE category_sub.sub_id IS NOT NULL;

UPDATE erp_material compatibility
JOIN md_material material ON material.id = compatibility.id
JOIN bas_material_subcategory subcategory ON subcategory.sub_id = material.sub_id
JOIN base_unit unit ON unit.id = material.unit_id
LEFT JOIN bas_material_thirdcat thirdcategory
       ON thirdcategory.third_code = material.third_code
SET compatibility.material_code = material.part_no,
    compatibility.material_name = material.part_name,
    compatibility.specification = material.spec_text,
    compatibility.category_id = COALESCE(
        thirdcategory.third_id + 3000000000,
        subcategory.sub_id + 2000000000),
    compatibility.material_type = CASE material.material_kind
        WHEN 2 THEN 'FINISHED'
        WHEN 3 THEN 'SEMI_FINISHED'
        ELSE 'RAW'
    END,
    compatibility.unit_code = unit.unit_code,
    compatibility.standard_cost = COALESCE(
        CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.standard_cost'))
             AS DECIMAL(18, 4)),
        compatibility.standard_cost,
        0),
    compatibility.sale_price = COALESCE(
        CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.sale_price'))
             AS DECIMAL(18, 4)),
        compatibility.sale_price,
        0),
    compatibility.safety_stock = material.safe_stock,
    compatibility.status = material.is_valid,
    compatibility.deleted = material.is_deleted,
    compatibility.remark = material.remark;
