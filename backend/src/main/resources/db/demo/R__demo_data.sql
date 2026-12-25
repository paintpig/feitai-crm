-- Repeatable demo dataset. This location is added only when
-- app.bootstrap.sample-data-enabled=true (development and tests).

INSERT IGNORE INTO erp_supplier
    (supplier_code, supplier_name, material_code, contact_name, mobile, status, deleted)
VALUES
    ('SUP-FT-001', '南通华材电子材料有限公司', 'HX', '张经理', '13800000001', 1, 0),
    ('SUP-GY-001', '惠州冠业电子有限公司', 'GY', '李经理', '13800000002', 1, 0);

INSERT IGNORE INTO erp_customer
    (customer_code, customer_name, contact_name, mobile, credit_limit, status, deleted)
VALUES
    ('CUS-FT-001', '上海联电设备有限公司', '李经理', '13900000001', 500000, 1, 0);

INSERT IGNORE INTO erp_warehouse
    (warehouse_code, warehouse_name, manager_name, status, deleted)
VALUES
    ('WH-FT-001', '飞泰主仓', '王仓管', 1, 0);

INSERT IGNORE INTO erp_location
    (warehouse_id, location_code, location_name, status)
SELECT warehouse.id, 'A-01-01', '原料库位 A-01-01', 1
FROM erp_warehouse warehouse
WHERE warehouse.warehouse_code = 'WH-FT-001'
  AND warehouse.deleted = 0;

INSERT INTO md_material
    (part_no, part_name, mat_flag, material_kind, cat_code, sub_id, third_code,
     spec_text, unit_id, safe_stock, parse_json, ext_json, supplier_code,
     is_bom_use, is_danger, is_valuable, is_valid, is_deleted, remark)
SELECT seed.part_no,
       seed.part_name,
       seed.mat_flag,
       seed.material_kind,
       subcategory.cat_code,
       subcategory.sub_id,
       seed.third_code,
       seed.spec_text,
       unit.id,
       seed.safe_stock,
       seed.parse_json,
       seed.ext_json,
       seed.supplier_code,
       seed.is_bom_use,
       0,
       0,
       1,
       0,
       NULL
FROM (
    SELECT
        '1132.0HX100LH06065' AS part_no,
        '阳极箔' AS part_name,
        '1' AS mat_flag,
        1 AS material_kind,
        '01-01' AS sub_code,
        '01-01-01' AS third_code,
        '高压化成箔 450V' AS spec_text,
        'M' AS unit_code,
        10000 AS safe_stock,
        '{"mat_flag":"1","part_no":"1132.0HX100LH06065","rule_code":"FOIL_ANODE","rule_inputs":{"voltage":"132.0","supplierCode":"HX","foilModel":"100LH06","widthMm":"6.5"},"material_type":"RAW"}' AS parse_json,
        '{"specification":"高压化成箔 450V","standard_cost":0.5500,"sale_price":0.0000,"material_type":"RAW","unit_code":"M","material_rule_code":"FOIL_ANODE","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"voltage":"132.0","supplierCode":"HX","foilModel":"100LH06","widthMm":"6.5"}}' AS ext_json,
        'SUP-FT-001' AS supplier_code,
        1 AS is_bom_use
    UNION ALL
    SELECT
        '2GY50CL04-2065', '阴极箔', '2', 1, '01-02', '01-02-01',
        '低压腐蚀箔', 'M', 8000,
        '{"mat_flag":"2","part_no":"2GY50CL04-2065","rule_code":"FOIL_CATHODE","rule_inputs":{"supplierCode":"GY","foilModel":"50CL04-2","widthMm":"6.5"},"material_type":"RAW"}',
        '{"specification":"低压腐蚀箔","standard_cost":0.3200,"sale_price":0.0000,"material_type":"RAW","unit_code":"M","material_rule_code":"FOIL_CATHODE","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"supplierCode":"GY","foilModel":"50CL04-2","widthMm":"6.5"}}',
        'SUP-GY-001', 1
    UNION ALL
    SELECT
        '5CP-01', '电解液', '5', 1, '01-05', '01-05-04',
        '高温长寿命电解液', 'L', 200,
        '{"mat_flag":"5","part_no":"5CP-01","rule_code":"ELECTROLYTE","rule_inputs":{"electrolyteModel":"CP-01"},"material_type":"AUXILIARY"}',
        '{"specification":"高温长寿命电解液","standard_cost":28.0000,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"L","material_rule_code":"ELECTROLYTE","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"electrolyteModel":"CP-01"}}',
        NULL, 0
    UNION ALL
    SELECT
        '6080118AN', '铝壳', '6', 1, '01-06', '01-06-01',
        '450V-220uF 专用铝壳', 'PCS', 3000,
        '{"mat_flag":"6","part_no":"6080118AN","rule_code":"CASE","rule_inputs":{"diameterMm":"8.0","heightMm":"11.8","burstCode":"A","neckCode":"N"},"material_type":"AUXILIARY"}',
        '{"specification":"450V-220uF 专用铝壳","standard_cost":0.1800,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"PCS","material_rule_code":"CASE","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"diameterMm":"8.0","heightMm":"11.8","burstCode":"A","neckCode":"N"}}',
        NULL, 0
    UNION ALL
    SELECT
        '7RP0732611', '胶塞', '7', 1, '01-07', '01-07-01',
        '耐高温密封胶塞', 'PCS', 3000,
        '{"mat_flag":"7","part_no":"7RP0732611","rule_code":"RUBBER","rule_inputs":{"rubberMaterial":"R","rubberAppearance":"P","diameterMm":"7.3","thicknessMm":"2.6","holeDiameterMm":"1.1"},"material_type":"AUXILIARY"}',
        '{"specification":"耐高温密封胶塞","standard_cost":0.0600,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"PCS","material_rule_code":"RUBBER","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"rubberMaterial":"R","rubberAppearance":"P","diameterMm":"7.3","thicknessMm":"2.6","holeDiameterMm":"1.1"}}',
        NULL, 0
    UNION ALL
    SELECT
        'RHS121M2G18303V1AZCZ30', '铝电解电容器', 'F', 2, '99-01', '99-01-02',
        '450V 220uF 105℃ 长寿命', 'PCS', 500,
        '{"mat_flag":"F","part_no":"RHS121M2G18303V1AZCZ30","rule_code":"PRODUCT","rule_inputs":{"leadType":"R","seriesCode":"HS","capacitanceCode":"121","toleranceCode":"M","voltageCode":"2G","diameterCode":"18","heightCode":"30","sealCode":"3","sleeveCode":"V","brandCode":"1","specialCode":"AZ","formingCode":"CZ","formingSizeCode":"30"},"material_type":"FINISHED"}',
        '{"specification":"450V 220uF 105℃ 长寿命","standard_cost":3.2000,"sale_price":8.6000,"material_type":"FINISHED","unit_code":"PCS","material_rule_code":"PRODUCT","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"leadType":"R","seriesCode":"HS","capacitanceCode":"121","toleranceCode":"M","voltageCode":"2G","diameterCode":"18","heightCode":"30","sealCode":"3","sleeveCode":"V","brandCode":"1","specialCode":"AZ","formingCode":"CZ","formingSizeCode":"30"}}',
        NULL, 1
    UNION ALL
    SELECT
        'SP-DJ-001', '钉卷机卷针', 'S', 1, '04-01', NULL,
        'DJ-300 专用', 'PCS', 5,
        '{"mat_flag":"S","part_no":"SP-DJ-001","rule_code":"GENERIC","rule_inputs":{"genericIdentifier":"SPDJ001"},"material_type":"AUXILIARY"}',
        '{"specification":"DJ-300 专用","standard_cost":120.0000,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"PCS","material_rule_code":"GENERIC","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"genericIdentifier":"SPDJ001"}}',
        NULL, 0
    UNION ALL
    SELECT
        'SP-HJ-001', '含浸缸密封圈', 'S', 1, '04-01', NULL,
        '耐电解液密封圈', 'PCS', 4,
        '{"mat_flag":"S","part_no":"SP-HJ-001","rule_code":"GENERIC","rule_inputs":{"genericIdentifier":"SPHJ001"},"material_type":"AUXILIARY"}',
        '{"specification":"耐电解液密封圈","standard_cost":85.0000,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"PCS","material_rule_code":"GENERIC","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"genericIdentifier":"SPHJ001"}}',
        NULL, 0
    UNION ALL
    SELECT
        'SP-LH-001', '老化柜温度传感器', 'S', 1, '04-01', NULL,
        'PT100 高温型', 'PCS', 2,
        '{"mat_flag":"S","part_no":"SP-LH-001","rule_code":"GENERIC","rule_inputs":{"genericIdentifier":"SPLH001"},"material_type":"AUXILIARY"}',
        '{"specification":"PT100 高温型","standard_cost":180.0000,"sale_price":0.0000,"material_type":"AUXILIARY","unit_code":"PCS","material_rule_code":"GENERIC","material_rule_version":"NTFT-A00-2026.8.6","material_rule_inputs":{"genericIdentifier":"SPLH001"}}',
        NULL, 0
) seed
JOIN bas_material_subcategory subcategory
  ON subcategory.sub_code = seed.sub_code
 AND subcategory.status = 1
 AND subcategory.is_deleted = 0
LEFT JOIN bas_material_thirdcat thirdcategory
  ON thirdcategory.third_code = seed.third_code
 AND thirdcategory.status = 1
 AND thirdcategory.is_deleted = 0
JOIN base_unit unit
  ON unit.unit_code = seed.unit_code
 AND unit.status = 1
 AND unit.is_deleted = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM md_material existing
    WHERE existing.part_no = seed.part_no
      AND existing.is_deleted = 0
)
AND (seed.third_code IS NULL OR thirdcategory.third_id IS NOT NULL);

INSERT INTO erp_material
    (id, material_code, material_name, specification, category_id,
     material_type, unit_code, standard_cost, sale_price, safety_stock,
     status, remark, created_at, updated_at, deleted)
SELECT material.id,
       material.part_no,
       material.part_name,
       material.spec_text,
       COALESCE(thirdcategory.third_id + 3000000000, subcategory.sub_id + 2000000000),
       CASE material.material_kind
           WHEN 2 THEN 'FINISHED'
           WHEN 3 THEN 'SEMI_FINISHED'
           ELSE 'RAW'
       END,
       unit.unit_code,
       COALESCE(CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.standard_cost'))
            AS DECIMAL(18, 4)), 0),
       COALESCE(CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.sale_price'))
            AS DECIMAL(18, 4)), 0),
       material.safe_stock,
       material.is_valid,
       material.remark,
       material.created_at,
       material.updated_at,
       material.is_deleted
FROM md_material material
JOIN bas_material_subcategory subcategory ON subcategory.sub_id = material.sub_id
LEFT JOIN bas_material_thirdcat thirdcategory ON thirdcategory.third_code = material.third_code
JOIN base_unit unit ON unit.id = material.unit_id
WHERE material.part_no IN (
    '1132.0HX100LH06065', '2GY50CL04-2065', '5CP-01',
    '6080118AN', '7RP0732611', 'RHS121M2G18303V1AZCZ30',
    'SP-DJ-001', 'SP-HJ-001', 'SP-LH-001'
)
ON DUPLICATE KEY UPDATE
    material_code = VALUES(material_code),
    material_name = VALUES(material_name),
    specification = VALUES(specification),
    category_id = VALUES(category_id),
    material_type = VALUES(material_type),
    unit_code = VALUES(unit_code),
    standard_cost = VALUES(standard_cost),
    sale_price = VALUES(sale_price),
    safety_stock = VALUES(safety_stock),
    status = VALUES(status),
    remark = VALUES(remark),
    deleted = VALUES(deleted);

INSERT IGNORE INTO erp_bom
    (bom_code, product_id, version_no, status, effective_date, remark)
SELECT 'BOM-FT-FG-001-V1', material.id, 'V1.0', 'ACTIVE', CURRENT_DATE,
       '南通飞泰 450V/220uF 标准BOM'
FROM md_material material
WHERE material.part_no = 'RHS121M2G18303V1AZCZ30'
  AND material.is_deleted = 0;

INSERT IGNORE INTO erp_bom_item
    (bom_id, material_id, quantity, loss_rate, sort_no)
SELECT bom.id, material.id, seed.quantity, seed.loss_rate, seed.sort_no
FROM erp_bom bom
JOIN (
    SELECT '1132.0HX100LH06065' AS part_no, 0.8000 AS quantity, 2.0000 AS loss_rate, 1 AS sort_no
    UNION ALL SELECT '2GY50CL04-2065', 0.6000, 2.0000, 2
    UNION ALL SELECT '5CP-01', 0.0020, 1.5000, 3
    UNION ALL SELECT '6080118AN', 1.0000, 1.0000, 4
    UNION ALL SELECT '7RP0732611', 1.0000, 1.0000, 5
) seed
JOIN md_material material
  ON material.part_no = seed.part_no
 AND material.is_deleted = 0
WHERE bom.bom_code = 'BOM-FT-FG-001-V1'
  AND bom.deleted = 0;

INSERT IGNORE INTO inv_stock
    (material_id, warehouse_id, location_id, batch_no,
     quantity, locked_quantity, unit_cost)
SELECT material.id, warehouse.id, 0, '', seed.quantity, 0,
       COALESCE(CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.standard_cost'))
            AS DECIMAL(18, 4)), 0)
FROM erp_warehouse warehouse
JOIN (
    SELECT '1132.0HX100LH06065' AS part_no, 50000 AS quantity
    UNION ALL SELECT '2GY50CL04-2065', 40000
    UNION ALL SELECT '5CP-01', 100
    UNION ALL SELECT '6080118AN', 3000
    UNION ALL SELECT '7RP0732611', 3000
    UNION ALL SELECT 'RHS121M2G18303V1AZCZ30', 100
) seed
JOIN md_material material
  ON material.part_no = seed.part_no
 AND material.is_deleted = 0
WHERE warehouse.warehouse_code = 'WH-FT-001'
  AND warehouse.deleted = 0;

INSERT INTO inv_stock_log
    (biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no,
     quantity_change, balance_after, unit_cost, remark, created_by)
SELECT 'OPENING', 'OPENING-20261211', 0, material.id, warehouse.id, 0, '',
       seed.quantity, seed.quantity,
       COALESCE(CAST(JSON_UNQUOTE(JSON_EXTRACT(material.ext_json, '$.standard_cost'))
            AS DECIMAL(18, 4)), 0),
       '系统期初库存', COALESCE(admin_user.id, 0)
FROM erp_warehouse warehouse
JOIN (
    SELECT '1132.0HX100LH06065' AS part_no, 50000 AS quantity
    UNION ALL SELECT '2GY50CL04-2065', 40000
    UNION ALL SELECT '5CP-01', 100
    UNION ALL SELECT '6080118AN', 3000
    UNION ALL SELECT '7RP0732611', 3000
    UNION ALL SELECT 'RHS121M2G18303V1AZCZ30', 100
) seed
JOIN md_material material
  ON material.part_no = seed.part_no
 AND material.is_deleted = 0
LEFT JOIN (
    SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0 LIMIT 1
) admin_user ON 1 = 1
WHERE warehouse.warehouse_code = 'WH-FT-001'
  AND warehouse.deleted = 0
  AND NOT EXISTS (
      SELECT 1
      FROM inv_stock_log existing
      WHERE existing.biz_type = 'OPENING'
        AND existing.biz_no = 'OPENING-20261211'
        AND existing.material_id = material.id
        AND existing.warehouse_id = warehouse.id
  );

INSERT IGNORE INTO erp_workshop
    (workshop_code, workshop_name, org_id, status)
SELECT 'WS-01', '电容器制造一车间', organization.id, 1
FROM sys_org_unit organization
WHERE organization.org_code = 'PROD'
  AND organization.deleted = 0;

INSERT IGNORE INTO erp_production_line
    (line_code, line_name, workshop_id, status)
SELECT seed.line_code, seed.line_name, workshop.id, 1
FROM erp_workshop workshop
JOIN (
    SELECT 'L-DJ-01' AS line_code, '钉卷生产线' AS line_name
    UNION ALL SELECT 'L-HJ-01', '含浸生产线'
    UNION ALL SELECT 'L-LH-01', '老化分选线'
) seed
WHERE workshop.workshop_code = 'WS-01';

INSERT IGNORE INTO erp_equipment
    (equipment_code, equipment_name, equipment_type, specification,
     maintenance_cycle_days, last_maintenance_date, manager_name,
     workshop_id, line_id, status)
SELECT seed.equipment_code, seed.equipment_name, seed.equipment_type,
       seed.specification, seed.cycle_days,
       DATE_SUB(CURRENT_DATE, INTERVAL 10 DAY), seed.manager_name,
       workshop.id, line.id, 1
FROM erp_workshop workshop
JOIN erp_production_line line ON line.workshop_id = workshop.id
JOIN (
    SELECT 'EQ-DJ-01' AS equipment_code, '全自动钉卷机' AS equipment_name,
           '钉卷机' AS equipment_type, 'DJ-300' AS specification,
           30 AS cycle_days, '王机修' AS manager_name, 'L-DJ-01' AS line_code
    UNION ALL
    SELECT 'EQ-HJ-01', '真空含浸机', '含浸机', 'HQ-50', 45, '王机修', 'L-HJ-01'
    UNION ALL
    SELECT 'EQ-LH-01', '老化烘箱', '老化柜', 'LH-200', 60, '李机修', 'L-LH-01'
) seed ON seed.line_code = line.line_code
WHERE workshop.workshop_code = 'WS-01';

INSERT IGNORE INTO eq_spare_part
    (part_code, part_name, material_id, spare_type, equipment_type, status)
SELECT seed.part_code, seed.part_name, material.id, 'MECHANICAL',
       seed.equipment_type, 1
FROM (
    SELECT 'SP-DJ-001' AS part_code, '钉卷机卷针' AS part_name,
           '钉卷机' AS equipment_type
    UNION ALL SELECT 'SP-HJ-001', '含浸缸密封圈', '含浸机'
    UNION ALL SELECT 'SP-LH-001', '老化柜温度传感器', '老化柜'
) seed
JOIN md_material material
  ON material.part_no = seed.part_code
 AND material.is_deleted = 0;

INSERT IGNORE INTO inv_stock
    (material_id, warehouse_id, location_id, batch_no,
     quantity, locked_quantity, unit_cost, received_at)
SELECT material.id, warehouse.id, location.id, 'SPARE',
       seed.quantity, 0, seed.unit_cost, CURRENT_TIMESTAMP(3)
FROM erp_warehouse warehouse
JOIN erp_location location
  ON location.warehouse_id = warehouse.id
 AND location.location_code = 'A-01-01'
JOIN (
    SELECT 'SP-DJ-001' AS part_no, 12 AS quantity, 120.00 AS unit_cost
    UNION ALL SELECT 'SP-HJ-001', 8, 85.00
    UNION ALL SELECT 'SP-LH-001', 4, 180.00
) seed
JOIN md_material material
  ON material.part_no = seed.part_no
 AND material.is_deleted = 0
WHERE warehouse.warehouse_code = 'WH-FT-001'
  AND warehouse.deleted = 0;

INSERT INTO inv_stock_log
    (biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no,
     quantity_change, balance_after, unit_cost, remark, created_by)
SELECT 'SPARE_OPENING', 'SPARE-OPENING-20261219', 0,
       material.id, warehouse.id, location.id, 'SPARE',
       seed.quantity, seed.quantity, seed.unit_cost,
       '设备备件期初库存', COALESCE(admin_user.id, 0)
FROM erp_warehouse warehouse
JOIN erp_location location
  ON location.warehouse_id = warehouse.id
 AND location.location_code = 'A-01-01'
JOIN (
    SELECT 'SP-DJ-001' AS part_no, 12 AS quantity, 120.00 AS unit_cost
    UNION ALL SELECT 'SP-HJ-001', 8, 85.00
    UNION ALL SELECT 'SP-LH-001', 4, 180.00
) seed
JOIN md_material material
  ON material.part_no = seed.part_no
 AND material.is_deleted = 0
LEFT JOIN (
    SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0 LIMIT 1
) admin_user ON 1 = 1
WHERE warehouse.warehouse_code = 'WH-FT-001'
  AND warehouse.deleted = 0
  AND NOT EXISTS (
      SELECT 1
      FROM inv_stock_log existing
      WHERE existing.biz_type = 'SPARE_OPENING'
        AND existing.biz_no = 'SPARE-OPENING-20261219'
        AND existing.material_id = material.id
        AND existing.warehouse_id = warehouse.id
  );
