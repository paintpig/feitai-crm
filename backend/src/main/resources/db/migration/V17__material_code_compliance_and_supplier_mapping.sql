ALTER TABLE erp_supplier
    ADD COLUMN material_code VARCHAR(2) NULL
        COMMENT '料号供货商别，NTFT-3-03-048 使用的 2 位代码'
        AFTER supplier_name,
    ADD UNIQUE KEY uk_erp_supplier_material_code (material_code, deleted);

UPDATE erp_supplier
SET material_code = 'HX'
WHERE supplier_code = 'SUP-FT-001'
  AND deleted = 0
  AND material_code IS NULL;

INSERT INTO erp_supplier
    (supplier_code, supplier_name, material_code, contact_name, mobile,
     status, deleted)
SELECT 'SUP-GY-001', '惠州冠业电子有限公司', 'GY', '李经理', '13800000002', 1, 0
WHERE NOT EXISTS (
    SELECT 1
    FROM erp_supplier
    WHERE supplier_code = 'SUP-GY-001'
);

UPDATE md_material
SET mat_flag = CASE part_no
        WHEN 'FT-RM-001' THEN '1'
        WHEN 'FT-RM-002' THEN '2'
        WHEN 'FT-AUX-001' THEN '5'
        WHEN 'FT-AUX-002' THEN '6'
        WHEN 'FT-AUX-003' THEN '7'
        WHEN 'FT-FG-001' THEN 'F'
    END,
    supplier_code = CASE part_no
        WHEN 'FT-RM-001' THEN 'SUP-FT-001'
        WHEN 'FT-RM-002' THEN 'SUP-GY-001'
        ELSE supplier_code
    END,
    part_no = CASE part_no
        WHEN 'FT-RM-001' THEN '1132.0HX100LH06065'
        WHEN 'FT-RM-002' THEN '2GY50CL04-2065'
        WHEN 'FT-AUX-001' THEN '5CP-01'
        WHEN 'FT-AUX-002' THEN '6080118AN'
        WHEN 'FT-AUX-003' THEN '7RP0732611'
        WHEN 'FT-FG-001' THEN 'RHS121M2G18303V1AZCZ30'
    END
WHERE part_no IN (
    'FT-RM-001', 'FT-RM-002', 'FT-AUX-001',
    'FT-AUX-002', 'FT-AUX-003', 'FT-FG-001'
);

UPDATE md_material
SET parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.part_no', part_no,
        '$.mat_flag', mat_flag
    ),
    ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_version', 'NTFT-A00-2026.8.6',
        '$.material_rule_code', CASE
            WHEN part_no = '1132.0HX100LH06065' THEN 'FOIL_ANODE'
            WHEN part_no = '2GY50CL04-2065' THEN 'FOIL_CATHODE'
            WHEN part_no = '5CP-01' THEN 'ELECTROLYTE'
            WHEN part_no = '6080118AN' THEN 'CASE'
            WHEN part_no = '7RP0732611' THEN 'RUBBER'
            WHEN part_no = 'RHS121M2G18303V1AZCZ30' THEN 'PRODUCT'
        END
    )
WHERE part_no IN (
    '1132.0HX100LH06065', '2GY50CL04-2065', '5CP-01',
    '6080118AN', '7RP0732611', 'RHS121M2G18303V1AZCZ30'
);

UPDATE erp_material compatibility
JOIN md_material material ON material.id = compatibility.id
SET compatibility.material_code = material.part_no
WHERE material.part_no IN (
    '1132.0HX100LH06065', '2GY50CL04-2065', '5CP-01',
    '6080118AN', '7RP0732611', 'RHS121M2G18303V1AZCZ30'
);
