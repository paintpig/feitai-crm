-- 04-01-99 was an application-only placeholder and is not part of the
-- factory's NTFT-ERP_bas_full_1204.sql category design. Generic equipment
-- spare parts belong to the nullable third-level design of subcategory 04-01.
UPDATE md_material material
JOIN bas_material_thirdcat third ON third.third_code = material.third_code
JOIN bas_material_subcategory sub ON sub.sub_code = third.sub_code
SET material.sub_id = sub.sub_id,
    material.third_code = NULL
WHERE third.third_code = '04-01-99';

DELETE FROM bas_material_thirdcat
WHERE third_code = '04-01-99';

-- Rebuild the legacy compatibility rows from md_material so every existing
-- material, including equipment spare parts, remains visible to downstream
-- purchase, warehouse, production, quality and equipment queries.
INSERT INTO erp_material
    (id, material_code, material_name, specification, category_id,
     material_type, unit_code, standard_cost, sale_price, safety_stock,
     status, remark, created_at, updated_at, deleted)
SELECT material.id,
       material.part_no,
       material.part_name,
       material.spec_text,
       COALESCE(third.third_id + 3000000000, sub.sub_id + 2000000000),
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
JOIN bas_material_subcategory sub ON sub.sub_id = material.sub_id
LEFT JOIN bas_material_thirdcat third
       ON third.third_code = material.third_code
      AND third.is_deleted = 0
JOIN base_unit unit ON unit.id = material.unit_id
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
