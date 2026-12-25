-- Complete built-in role defaults and replace coarse ERP edit permissions
-- with action-level permissions so duties can be separated.

SET @personnel_id := (
    SELECT id FROM sys_permission
    WHERE permission_code = 'personnel:catalog' AND deleted = 0
    LIMIT 1
);

INSERT INTO sys_permission
    (parent_id, permission_code, permission_name, permission_type,
     route_path, sort_no, visible, status)
VALUES
    (0, 'profile:view', '个人中心', 'MENU', '/profile', 5, 0, 1),
    (@personnel_id, 'account:view', '账号管理', 'MENU', '/accounts', 235, 1, 1)
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    route_path = VALUES(route_path),
    sort_no = VALUES(sort_no),
    visible = VALUES(visible),
    status = 1,
    deleted = 0;

SET @account_id := (
    SELECT id FROM sys_permission
    WHERE permission_code = 'account:view' AND deleted = 0
    LIMIT 1
);
SET @purchase_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'purchase:view' AND deleted = 0 LIMIT 1
);
SET @production_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'production:view' AND deleted = 0 LIMIT 1
);
SET @sales_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'sales:view' AND deleted = 0 LIMIT 1
);
SET @warehouse_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'warehouse:view' AND deleted = 0 LIMIT 1
);
SET @equipment_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'equipment:view' AND deleted = 0 LIMIT 1
);
SET @quality_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'quality:view' AND deleted = 0 LIMIT 1
);

INSERT INTO sys_permission
    (parent_id, permission_code, permission_name, permission_type,
     sort_no, visible, status)
VALUES
    (@account_id, 'account:edit', '维护登录账号', 'ACTION', 236, 1, 1),

    (@purchase_id, 'purchase:requisition', '创建采购申请', 'ACTION', 122, 1, 1),
    (@purchase_id, 'purchase:order', '创建采购订单', 'ACTION', 123, 1, 1),
    (@purchase_id, 'purchase:receipt', '登记到货入库', 'ACTION', 124, 1, 1),
    (@purchase_id, 'purchase:receipt-post', '确认采购入库', 'ACTION', 125, 1, 1),

    (@sales_id, 'sales:order', '创建销售订单', 'ACTION', 142, 1, 1),
    (@sales_id, 'sales:delivery', '创建销售出库', 'ACTION', 143, 1, 1),
    (@sales_id, 'sales:delivery-post', '确认销售出库', 'ACTION', 144, 1, 1),
    (@sales_id, 'sales:return', '创建销售退货', 'ACTION', 145, 1, 1),
    (@sales_id, 'sales:return-post', '确认销售退货', 'ACTION', 146, 1, 1),

    (@production_id, 'production:work-order', '创建生产工单', 'ACTION', 132, 1, 1),
    (@production_id, 'production:route', '维护工艺路线', 'ACTION', 133, 1, 1),
    (@production_id, 'production:release', '下达生产工单', 'ACTION', 134, 1, 1),
    (@production_id, 'production:issue', '生产领料', 'ACTION', 135, 1, 1),
    (@production_id, 'production:report', '工序报工', 'ACTION', 136, 1, 1),
    (@production_id, 'production:finish', '完工入库', 'ACTION', 137, 1, 1),

    (@warehouse_id, 'warehouse:location', '维护库位', 'ACTION', 117, 1, 1),
    (@warehouse_id, 'warehouse:transfer', '创建调拨单', 'ACTION', 118, 1, 1),
    (@warehouse_id, 'warehouse:transfer-post', '过账或冲销调拨', 'ACTION', 119, 1, 1),
    (@warehouse_id, 'warehouse:check', '创建或录入盘点', 'ACTION', 120, 1, 1),
    (@warehouse_id, 'warehouse:check-post', '过账盘点', 'ACTION', 121, 1, 1),
    (@warehouse_id, 'warehouse:other-io', '创建其他出入库', 'ACTION', 122, 1, 1),
    (@warehouse_id, 'warehouse:other-io-post', '过账其他出入库', 'ACTION', 123, 1, 1),
    (@warehouse_id, 'warehouse:adjustment', '创建库存调整', 'ACTION', 124, 1, 1),
    (@warehouse_id, 'warehouse:adjustment-post', '过账库存调整', 'ACTION', 125, 1, 1),
    (@warehouse_id, 'warehouse:freeze', '冻结或解冻库存', 'ACTION', 126, 1, 1),

    (@equipment_id, 'equipment:device', '维护设备档案', 'ACTION', 152, 1, 1),
    (@equipment_id, 'equipment:check', '设备点检', 'ACTION', 153, 1, 1),
    (@equipment_id, 'equipment:downtime', '设备停机管理', 'ACTION', 154, 1, 1),
    (@equipment_id, 'equipment:maintenance', '维修保养管理', 'ACTION', 155, 1, 1),
    (@equipment_id, 'equipment:spare-part', '维护备件档案', 'ACTION', 156, 1, 1),
    (@equipment_id, 'equipment:spare-inbound', '创建备件入库', 'ACTION', 157, 1, 1),
    (@equipment_id, 'equipment:spare-inbound-post', '过账备件入库', 'ACTION', 158, 1, 1),
    (@equipment_id, 'equipment:spare-issue', '创建备件领用', 'ACTION', 159, 1, 1),
    (@equipment_id, 'equipment:spare-issue-post', '过账备件领用', 'ACTION', 160, 1, 1),

    (@quality_id, 'quality:standard', '维护检验标准与缺陷', 'ACTION', 163, 1, 1),
    (@quality_id, 'quality:plan', '维护质检方案', 'ACTION', 164, 1, 1),
    (@quality_id, 'quality:inspection', '创建与录入检验', 'ACTION', 165, 1, 1),
    (@quality_id, 'quality:defect', '处置不良记录', 'ACTION', 166, 1, 1)
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    sort_no = VALUES(sort_no),
    visible = VALUES(visible),
    status = 1,
    deleted = 0;

-- Preserve access for custom roles that previously held an old module:edit grant.
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT legacy_grant.role_id, replacement.id
FROM sys_role_permission legacy_grant
JOIN sys_permission legacy
  ON legacy.id = legacy_grant.permission_id
 AND legacy.deleted = 0
JOIN (
    SELECT 'purchase:edit' AS legacy_code, 'purchase:requisition' AS replacement_code
    UNION ALL SELECT 'purchase:edit', 'purchase:order'
    UNION ALL SELECT 'purchase:edit', 'purchase:receipt'
    UNION ALL SELECT 'purchase:edit', 'purchase:receipt-post'
    UNION ALL SELECT 'sales:edit', 'sales:order'
    UNION ALL SELECT 'sales:edit', 'sales:delivery'
    UNION ALL SELECT 'sales:edit', 'sales:delivery-post'
    UNION ALL SELECT 'sales:edit', 'sales:return'
    UNION ALL SELECT 'sales:edit', 'sales:return-post'
    UNION ALL SELECT 'production:edit', 'production:work-order'
    UNION ALL SELECT 'production:edit', 'production:route'
    UNION ALL SELECT 'production:edit', 'production:release'
    UNION ALL SELECT 'production:edit', 'production:issue'
    UNION ALL SELECT 'production:edit', 'production:report'
    UNION ALL SELECT 'production:edit', 'production:finish'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:location'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:transfer'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:transfer-post'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:check'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:check-post'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:other-io'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:other-io-post'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:adjustment'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:adjustment-post'
    UNION ALL SELECT 'warehouse:edit', 'warehouse:freeze'
    UNION ALL SELECT 'equipment:edit', 'equipment:device'
    UNION ALL SELECT 'equipment:edit', 'equipment:check'
    UNION ALL SELECT 'equipment:edit', 'equipment:downtime'
    UNION ALL SELECT 'equipment:edit', 'equipment:maintenance'
    UNION ALL SELECT 'equipment:edit', 'equipment:spare-part'
    UNION ALL SELECT 'equipment:edit', 'equipment:spare-inbound'
    UNION ALL SELECT 'equipment:edit', 'equipment:spare-inbound-post'
    UNION ALL SELECT 'equipment:edit', 'equipment:spare-issue'
    UNION ALL SELECT 'equipment:edit', 'equipment:spare-issue-post'
    UNION ALL SELECT 'quality:edit', 'quality:standard'
    UNION ALL SELECT 'quality:edit', 'quality:plan'
    UNION ALL SELECT 'quality:edit', 'quality:inspection'
    UNION ALL SELECT 'quality:edit', 'quality:defect'
) mapping ON mapping.legacy_code = legacy.permission_code
JOIN sys_permission replacement
  ON replacement.permission_code = mapping.replacement_code
 AND replacement.deleted = 0
WHERE legacy_grant.deleted = 0
ON DUPLICATE KEY UPDATE
    deleted = 0;

-- The coarse business edit permissions are no longer granted by the application.
UPDATE sys_role_permission role_permission
JOIN sys_permission permission ON permission.id = role_permission.permission_id
SET role_permission.deleted = 1
WHERE permission.permission_code IN (
    'purchase:edit',
    'sales:edit',
    'production:edit',
    'warehouse:edit',
    'equipment:edit',
    'quality:edit'
);

UPDATE sys_permission
SET deleted = 1,
    status = 0
WHERE permission_code IN (
    'purchase:edit',
    'sales:edit',
    'production:edit',
    'warehouse:edit',
    'equipment:edit',
    'quality:edit'
);

-- Built-in roles now work out of the box.
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role.id, permission.id
FROM sys_role role
JOIN sys_permission permission
  ON permission.deleted = 0
 AND permission.status = 1
 AND (
     role.role_code = 'SUPER_ADMIN'
     OR (
         role.role_code = 'HR_ADMIN'
         AND permission.permission_code IN (
             'profile:view', 'dashboard:view',
             'employee:view', 'employee:edit',
             'organization:view', 'organization:edit',
             'position:view', 'position:edit'
         )
     )
     OR (
         role.role_code = 'DEPT_MANAGER'
         AND permission.permission_code IN (
             'profile:view', 'dashboard:view',
             'employee:view', 'employee:edit',
             'organization:view', 'position:view'
         )
     )
     OR (
         role.role_code = 'EMPLOYEE'
         AND permission.permission_code = 'profile:view'
     )
 )
WHERE role.deleted = 0
  AND role.status = 1
ON DUPLICATE KEY UPDATE
    deleted = 0;
