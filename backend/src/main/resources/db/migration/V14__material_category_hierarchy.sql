SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'erp_material_category'
       AND column_name = 'default_warehouse_zone') = 0,
    'ALTER TABLE erp_material_category ADD COLUMN default_warehouse_zone VARCHAR(16) NULL AFTER level_no',
    'SELECT 1');
PREPARE category_ddl FROM @ddl;
EXECUTE category_ddl;
DEALLOCATE PREPARE category_ddl;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'erp_material_category'
       AND column_name = 'mat_flag') = 0,
    'ALTER TABLE erp_material_category ADD COLUMN mat_flag VARCHAR(2) NULL AFTER default_warehouse_zone',
    'SELECT 1');
PREPARE category_ddl FROM @ddl;
EXECUTE category_ddl;
DEALLOCATE PREPARE category_ddl;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'erp_material_category'
       AND column_name = 'sort_no') = 0,
    'ALTER TABLE erp_material_category ADD COLUMN sort_no INT NOT NULL DEFAULT 0 AFTER mat_flag',
    'SELECT 1');
PREPARE category_ddl FROM @ddl;
EXECUTE category_ddl;
DEALLOCATE PREPARE category_ddl;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'erp_material_category'
       AND column_name = 'remark') = 0,
    'ALTER TABLE erp_material_category ADD COLUMN remark VARCHAR(500) NULL AFTER status',
    'SELECT 1');
PREPARE category_ddl FROM @ddl;
EXECUTE category_ddl;
DEALLOCATE PREPARE category_ddl;

INSERT INTO erp_material_category
    (parent_id, category_code, category_name, level_no, default_warehouse_zone,
     sort_no, status, remark)
VALUES
    (0, '01', '主材', 1, 'A', 1, 1, '核心贵重物料，恒温仓，FIFO，月盘'),
    (0, '02', '生产辅材', 1, 'C', 2, 1, '化学品入危化仓，双人双锁'),
    (0, '03', '包装材料', 1, 'E', 3, 1, '栈板批量存放'),
    (0, '04', '设备备件', 1, 'G', 4, 1, '设置安全库存'),
    (0, '05', '治具量具', 1, 'G', 5, 1, '借用归还登记，量具定期校验'),
    (0, '06', '劳保办公用品', 1, 'I', 6, 1, '按月申领'),
    (0, '99', '成品', 1, 'E', 7, 1, '按客户/型号分区，先进先出')
ON DUPLICATE KEY UPDATE
    parent_id = 0,
    category_name = VALUES(category_name),
    level_no = 1,
    default_warehouse_zone = VALUES(default_warehouse_zone),
    sort_no = VALUES(sort_no),
    status = 1,
    remark = VALUES(remark);

INSERT INTO erp_material_category
    (parent_id, category_code, category_name, level_no, mat_flag, sort_no, status, remark)
SELECT parent.id, seed.seed_code, seed.seed_name, 2, seed.mat_flag, 0, 1, seed.seed_remark
FROM (
    SELECT '01-01' AS seed_code, '01' AS parent_code, '阳极箔' AS seed_name, '1' AS mat_flag, NULL AS seed_remark
    UNION ALL SELECT '01-02', '01', '阴极箔', '2', NULL
    UNION ALL SELECT '01-03', '01', '电解纸', '3', NULL
    UNION ALL SELECT '01-04', '01', '引线/导针', '4', NULL
    UNION ALL SELECT '01-05', '01', '电解液', '5', NULL
    UNION ALL SELECT '01-06', '01', '铝壳', '6', NULL
    UNION ALL SELECT '01-07', '01', '胶塞', '7', NULL
    UNION ALL SELECT '01-08', '01', '套管', '8', NULL
    UNION ALL SELECT '01-09', '01', '导箔条', '9', NULL
    UNION ALL SELECT '01-0A', '01', '盖板(牛角)', 'A', NULL
    UNION ALL SELECT '01-0B', '01', '垫片(牛角)', 'B', NULL
    UNION ALL SELECT '01-0C', '01', '铝华司', 'C', NULL
    UNION ALL SELECT '02-01', '02', '工艺化学品', NULL, NULL
    UNION ALL SELECT '02-02', '02', '制程耗材', NULL, NULL
    UNION ALL SELECT '02-03', '02', '焊料辅料', NULL, NULL
    UNION ALL SELECT '03-01', '03', '内包装', NULL, NULL
    UNION ALL SELECT '03-02', '03', '外包装', NULL, NULL
    UNION ALL SELECT '04-01', '04', '通用备件', NULL, NULL
    UNION ALL SELECT '04-02', '04', '钉卷备件', NULL, NULL
    UNION ALL SELECT '04-03', '04', '组立备件', NULL, NULL
    UNION ALL SELECT '04-04', '04', '老化测试备件', NULL, NULL
    UNION ALL SELECT '05-01', '05', '模具治具', NULL, NULL
    UNION ALL SELECT '05-02', '05', '检测量具', NULL, NULL
    UNION ALL SELECT '06-01', '06', '劳保防护', NULL, NULL
    UNION ALL SELECT '06-02', '06', '清洁物资', NULL, NULL
    UNION ALL SELECT '06-03', '06', '办公用品', NULL, NULL
    UNION ALL SELECT '99-01', '99', '引线式电容', NULL, NULL
    UNION ALL SELECT '99-02', '99', '牛角/螺栓电容', NULL, NULL
    UNION ALL SELECT '99-03', '99', '贴片电容', NULL, NULL
) seed
JOIN erp_material_category parent ON parent.category_code = seed.parent_code
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    category_name = VALUES(category_name),
    level_no = 2,
    mat_flag = VALUES(mat_flag),
    status = 1,
    remark = VALUES(remark);

INSERT INTO erp_material_category
    (parent_id, category_code, category_name, level_no, mat_flag, sort_no, status, remark)
SELECT parent.id, seed.seed_code, seed.seed_name, 3, seed.mat_flag, 0, 1, seed.seed_remark
FROM (
    SELECT '01-01-01' AS seed_code, '01-01' AS parent_code,
           '高压阳极箔' AS seed_name, NULL AS mat_flag,
           '化成高压系列' AS seed_remark
    UNION ALL SELECT '01-01-02', '01-01', '中压阳极箔', NULL, '化成中压系列'
    UNION ALL SELECT '01-01-03', '01-01', '低压阳极箔', NULL, '化成低压系列'
    UNION ALL SELECT '01-02-01', '01-02', '普通阴极箔', NULL, NULL
    UNION ALL SELECT '01-02-02', '01-02', '加压阴极箔', NULL, '带加压处理'
    UNION ALL SELECT '01-03-01', '01-03', '高压电解纸', NULL, NULL
    UNION ALL SELECT '01-03-02', '01-03', '中压电解纸', NULL, NULL
    UNION ALL SELECT '01-03-03', '01-03', '低压电解纸', NULL, NULL
    UNION ALL SELECT '01-04-01', '01-04', '普通引线', NULL, 'CP引线'
    UNION ALL SELECT '01-04-02', '01-04', '贴片焊片引线', NULL, '贴片产品用'
    UNION ALL SELECT '01-04-03', '01-04', '螺栓端子引线', NULL, '牛角产品'
    UNION ALL SELECT '01-04-04', '01-04', '铆钉引线', NULL, NULL
    UNION ALL SELECT '01-05-01', '01-05', '溶质', NULL, '电解液溶质'
    UNION ALL SELECT '01-05-02', '01-05', '溶剂', NULL, '电解液溶剂'
    UNION ALL SELECT '01-05-03', '01-05', '添加剂', NULL, '各类添加剂'
    UNION ALL SELECT '01-05-04', '01-05', '成品配好电解液', NULL, '直接投料电解液'
    UNION ALL SELECT '01-06-01', '01-06', '液态铝壳', NULL, '普通引线产品'
    UNION ALL SELECT '01-06-02', '01-06', '贴片铝壳', NULL, '贴片电容'
    UNION ALL SELECT '01-06-03', '01-06', '牛角大壳', NULL, '螺栓式大体积铝壳'
    UNION ALL SELECT '01-07-01', '01-07', '丁基胶塞', NULL, NULL
    UNION ALL SELECT '01-07-02', '01-07', '乙丙胶塞', NULL, NULL
    UNION ALL SELECT '01-07-03', '01-07', '混合胶塞', NULL, NULL
    UNION ALL SELECT '01-08-01', '01-08', 'PVC套管', NULL, NULL
    UNION ALL SELECT '01-08-02', '01-08', 'PET套管', NULL, NULL
    UNION ALL SELECT '01-09-01', '01-09', '正极导箔条', NULL, NULL
    UNION ALL SELECT '01-09-02', '01-09', '负极导箔条', NULL, NULL
    UNION ALL SELECT '01-0A-01', '01-0A', '两针铁盖板', NULL, NULL
    UNION ALL SELECT '01-0A-02', '01-0A', '自锁盖板', NULL, NULL
    UNION ALL SELECT '01-0A-03', '01-0A', '螺栓盖板', NULL, NULL
    UNION ALL SELECT '01-0B-01', '01-0B', '黑色垫片', NULL, NULL
    UNION ALL SELECT '01-0B-02', '01-0B', '其他颜色垫片', NULL, NULL
    UNION ALL SELECT '01-0C-01', '01-0C', '普通铝华司', NULL, NULL
    UNION ALL SELECT '02-01-01', '02-01', '氨水', NULL, NULL
    UNION ALL SELECT '02-01-02', '02-01', '硝酸', NULL, NULL
    UNION ALL SELECT '02-01-03', '02-01', '无水乙醇', NULL, NULL
    UNION ALL SELECT '02-01-04', '02-01', '钝化液', NULL, NULL
    UNION ALL SELECT '02-01-05', '02-01', '清洗助剂', NULL, NULL
    UNION ALL SELECT '02-02-01', '02-02', '胶带', NULL, NULL
    UNION ALL SELECT '02-02-02', '02-02', '无尘布', NULL, NULL
    UNION ALL SELECT '02-02-03', '02-02', '过滤棉', NULL, NULL
    UNION ALL SELECT '02-02-04', '02-02', '耐高温套管', NULL, NULL
    UNION ALL SELECT '02-03-01', '02-03', '低温焊锡丝', NULL, NULL
    UNION ALL SELECT '02-03-02', '02-03', '锡膏', NULL, NULL
    UNION ALL SELECT '02-03-03', '02-03', '助焊剂', NULL, NULL
    UNION ALL SELECT '03-01-01', '03-01', 'PVC/PET套管', NULL, NULL
    UNION ALL SELECT '03-01-02', '03-01', '纸带编带', NULL, NULL
    UNION ALL SELECT '03-01-03', '03-01', '托盘', NULL, NULL
    UNION ALL SELECT '03-01-04', '03-01', '吸塑盒', NULL, NULL
    UNION ALL SELECT '03-02-01', '03-02', '纸箱', NULL, NULL
    UNION ALL SELECT '03-02-02', '03-02', '合格证标签', NULL, NULL
    UNION ALL SELECT '03-02-03', '03-02', '泡沫', NULL, NULL
    UNION ALL SELECT '03-02-04', '03-02', '缠绕膜', NULL, NULL
    UNION ALL SELECT '04-01-01', '04-01', '泵体配件', NULL, NULL
    UNION ALL SELECT '04-01-02', '04-01', '气缸', NULL, NULL
    UNION ALL SELECT '04-01-03', '04-01', '传感器', NULL, NULL
    UNION ALL SELECT '04-01-04', '04-01', '加热管', NULL, NULL
    UNION ALL SELECT '04-01-05', '04-01', '轴承', NULL, NULL
    UNION ALL SELECT '04-01-06', '04-01', '密封圈', NULL, NULL
    UNION ALL SELECT '04-01-07', '04-01', '滤芯', NULL, NULL
    UNION ALL SELECT '04-01-99', '04-01', '其他设备备件', NULL, '设备模块通用备件分类'
    UNION ALL SELECT '04-02-01', '04-02', '正负钉针', NULL, NULL
    UNION ALL SELECT '04-02-02', '04-02', '剪刀', NULL, NULL
    UNION ALL SELECT '04-02-03', '04-02', '中膜底膜', NULL, NULL
    UNION ALL SELECT '04-02-04', '04-02', '导箔轮', NULL, NULL
    UNION ALL SELECT '04-02-05', '04-02', '毛刷', NULL, NULL
    UNION ALL SELECT '04-03-01', '04-03', '封口针', NULL, NULL
    UNION ALL SELECT '04-03-02', '04-03', '束腰轮', NULL, NULL
    UNION ALL SELECT '04-03-03', '04-03', '束膜', NULL, NULL
    UNION ALL SELECT '04-04-01', '04-04', '测试片', NULL, NULL
    UNION ALL SELECT '04-04-02', '04-04', '充电片', NULL, NULL
    UNION ALL SELECT '05-01-01', '05-01', '裁切模具', NULL, NULL
    UNION ALL SELECT '05-01-02', '05-01', '卷绕治具', NULL, NULL
    UNION ALL SELECT '05-02-01', '05-02', '卡尺千分尺', NULL, NULL
    UNION ALL SELECT '05-02-02', '05-02', '内阻测试仪标准件', NULL, NULL
    UNION ALL SELECT '06-01-01', '06-01', '无尘服', NULL, NULL
    UNION ALL SELECT '06-01-02', '06-01', '防静电鞋', NULL, NULL
    UNION ALL SELECT '06-01-03', '06-01', '手套口罩耳塞', NULL, NULL
    UNION ALL SELECT '06-02-01', '06-02', '清洁剂', NULL, NULL
    UNION ALL SELECT '06-02-02', '06-02', '垃圾桶', NULL, NULL
    UNION ALL SELECT '06-03-01', '06-03', '打印纸文具', NULL, NULL
    UNION ALL SELECT '99-01-01', '99-01', 'CD11系列引线电容', NULL, NULL
    UNION ALL SELECT '99-01-02', '99-01', 'CD26系列引线电容', NULL, NULL
    UNION ALL SELECT '99-02-01', '99-02', 'CD29系列牛角螺栓电容', NULL, NULL
    UNION ALL SELECT '99-03-01', '99-03', 'VH/VG贴片系列', NULL, NULL
) seed
JOIN erp_material_category parent ON parent.category_code = seed.parent_code
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    category_name = VALUES(category_name),
    level_no = 3,
    mat_flag = VALUES(mat_flag),
    status = 1,
    remark = VALUES(remark);

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '01-01-01'
SET material.category_id = category.id
WHERE material.material_code = 'FT-RM-001';

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '01-02-01'
SET material.category_id = category.id
WHERE material.material_code = 'FT-RM-002';

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '01-05-04'
SET material.category_id = category.id
WHERE material.material_code = 'FT-AUX-001';

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '01-06-01'
SET material.category_id = category.id
WHERE material.material_code = 'FT-AUX-002';

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '01-07-01'
SET material.category_id = category.id
WHERE material.material_code = 'FT-AUX-003';

UPDATE erp_material material
JOIN erp_material_category category ON category.category_code = '99-01-02'
SET material.category_id = category.id
WHERE material.material_code = 'FT-FG-001';

UPDATE erp_material material
JOIN erp_material_category old_category ON old_category.id = material.category_id
JOIN erp_material_category target_category
    ON target_category.category_code = CASE old_category.category_code
        WHEN 'RAW_MATERIAL' THEN '01'
        WHEN 'AUXILIARY' THEN '02'
        WHEN 'FINISHED_GOODS' THEN '99'
        WHEN 'SPARE_PARTS' THEN '04-01-99'
    END
SET material.category_id = target_category.id
WHERE old_category.category_code IN
    ('RAW_MATERIAL', 'AUXILIARY', 'FINISHED_GOODS', 'SPARE_PARTS');

UPDATE erp_material_category
SET status = 0
WHERE category_code IN
    ('RAW_MATERIAL', 'AUXILIARY', 'FINISHED_GOODS', 'SPARE_PARTS');
