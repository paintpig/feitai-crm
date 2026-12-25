-- System reference data required by every environment. Business/demo records
-- live in db/demo and are loaded only when sample data is enabled.

INSERT INTO sys_org_unit
    (parent_id, org_code, org_name, org_type, tree_path, level_no, sort_no, status)
VALUES
    (0, 'FEITAI', '南通飞泰科技', 'COMPANY', '/', 1, 0, 1)
ON DUPLICATE KEY UPDATE
    org_name = VALUES(org_name),
    org_type = VALUES(org_type),
    status = 1,
    deleted = 0;

SET @company_id := (
    SELECT id FROM sys_org_unit WHERE org_code = 'FEITAI' AND deleted = 0 LIMIT 1
);
UPDATE sys_org_unit
SET parent_id = 0,
    tree_path = CONCAT('/', id, '/'),
    level_no = 1,
    status = 1,
    deleted = 0
WHERE id = @company_id;

INSERT INTO sys_org_unit
    (parent_id, org_code, org_name, org_type, tree_path, level_no, sort_no, status)
VALUES
    (@company_id, 'ADMIN', '综合管理部', 'DEPARTMENT', '/', 2, 10, 1),
    (@company_id, 'PROD', '生产部', 'DEPARTMENT', '/', 2, 20, 1),
    (@company_id, 'PUR', '采购部', 'DEPARTMENT', '/', 2, 30, 1),
    (@company_id, 'SALES', '销售部', 'DEPARTMENT', '/', 2, 40, 1),
    (@company_id, 'QA', '质量部', 'DEPARTMENT', '/', 2, 50, 1),
    (@company_id, 'WH', '仓储部', 'DEPARTMENT', '/', 2, 60, 1),
    (@company_id, 'EQ', '设备动力部', 'DEPARTMENT', '/', 2, 70, 1)
ON DUPLICATE KEY UPDATE
    org_name = VALUES(org_name),
    org_type = VALUES(org_type),
    status = 1,
    deleted = 0;

UPDATE sys_org_unit child
JOIN sys_org_unit parent ON parent.id = child.parent_id
SET child.tree_path = CONCAT(parent.tree_path, child.id, '/'),
    child.level_no = parent.level_no + 1
WHERE child.parent_id = @company_id
  AND child.deleted = 0;

INSERT INTO sys_position
    (position_code, position_name, job_level, sort_no, status)
VALUES
    ('ADMIN', '系统管理员', 'P1', 0, 1),
    ('HR', '人事专员', 'P2', 0, 1),
    ('MANAGER', '部门负责人', 'P3', 0, 1),
    ('STAFF', '普通员工', 'P4', 0, 1)
ON DUPLICATE KEY UPDATE
    position_name = VALUES(position_name),
    job_level = VALUES(job_level),
    status = 1,
    deleted = 0;

INSERT INTO sys_permission
    (parent_id, permission_code, permission_name, permission_type,
     route_path, sort_no, visible, status)
VALUES
    (0, 'dashboard:view', '工作台', 'MENU', '/dashboard', 10, 1, 1),
    (0, 'personnel:catalog', '人员权限', 'CATALOG', NULL, 20, 1, 1),
    (0, 'master:view', '基础资料', 'MENU', '/master-data', 100, 1, 1),
    (0, 'inventory:view', '库存中心', 'MENU', '/inventory', 110, 1, 1),
    (0, 'warehouse:view', '仓库管理', 'MENU', '/warehouse', 115, 1, 1),
    (0, 'purchase:view', '采购管理', 'MENU', '/purchase', 120, 1, 1),
    (0, 'production:view', '生产管理', 'MENU', '/production', 130, 1, 1),
    (0, 'sales:view', '销售管理', 'MENU', '/sales', 140, 1, 1),
    (0, 'equipment:view', '设备管理', 'MENU', '/equipment', 150, 1, 1),
    (0, 'quality:view', '质检管理', 'MENU', '/quality', 160, 1, 1)
ON DUPLICATE KEY UPDATE
    parent_id = 0,
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    route_path = VALUES(route_path),
    sort_no = VALUES(sort_no),
    visible = 1,
    status = 1,
    deleted = 0;

SET @personnel_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'personnel:catalog'
);
SET @master_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'master:view'
);
SET @warehouse_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'warehouse:view'
);
SET @purchase_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'purchase:view'
);
SET @production_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'production:view'
);
SET @sales_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'sales:view'
);
SET @equipment_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'equipment:view'
);
SET @quality_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'quality:view'
);

INSERT INTO sys_permission
    (parent_id, permission_code, permission_name, permission_type,
     route_path, sort_no, visible, status)
VALUES
    (@personnel_id, 'employee:view', '员工档案', 'MENU', '/employees', 210, 1, 1),
    (@personnel_id, 'organization:view', '组织架构', 'MENU', '/organizations', 220, 1, 1),
    (@personnel_id, 'position:view', '岗位管理', 'MENU', '/positions', 230, 1, 1),
    (@personnel_id, 'role:view', '角色管理', 'MENU', '/roles', 240, 1, 1),
    (@personnel_id, 'permission:view', '权限资源', 'MENU', '/permissions', 250, 1, 1),
    (@personnel_id, 'grant:view', '人员授权', 'MENU', '/grants', 260, 1, 1)
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    route_path = VALUES(route_path),
    sort_no = VALUES(sort_no),
    visible = 1,
    status = 1,
    deleted = 0;

SET @employee_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'employee:view'
);
SET @organization_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'organization:view'
);
SET @position_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'position:view'
);
SET @role_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'role:view'
);
SET @permission_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'permission:view'
);
SET @grant_id := (
    SELECT id FROM sys_permission WHERE permission_code = 'grant:view'
);

INSERT INTO sys_permission
    (parent_id, permission_code, permission_name, permission_type,
     route_path, sort_no, visible, status)
VALUES
    (@employee_id, 'employee:edit', '维护员工', 'ACTION', NULL, 211, 1, 1),
    (@organization_id, 'organization:edit', '维护组织', 'ACTION', NULL, 221, 1, 1),
    (@position_id, 'position:edit', '维护岗位', 'ACTION', NULL, 231, 1, 1),
    (@role_id, 'role:edit', '维护角色', 'ACTION', NULL, 241, 1, 1),
    (@permission_id, 'permission:edit', '维护权限', 'ACTION', NULL, 251, 1, 1),
    (@grant_id, 'grant:edit', '分配权限', 'ACTION', NULL, 261, 1, 1),
    (@master_id, 'master:edit', '维护基础资料', 'ACTION', NULL, 101, 1, 1),
    (@warehouse_id, 'warehouse:edit', '维护仓库业务', 'ACTION', NULL, 116, 1, 1),
    (@purchase_id, 'purchase:edit', '维护采购业务', 'ACTION', NULL, 121, 1, 1),
    (@production_id, 'production:edit', '维护生产业务', 'ACTION', NULL, 131, 1, 1),
    (@sales_id, 'sales:edit', '维护销售业务', 'ACTION', NULL, 141, 1, 1),
    (@equipment_id, 'equipment:edit', '维护设备业务', 'ACTION', NULL, 151, 1, 1),
    (@quality_id, 'quality:edit', '维护质检业务', 'ACTION', NULL, 161, 1, 1),
    (@quality_id, 'quality:approve', '审核放行质检单据', 'ACTION', NULL, 162, 1, 1)
ON DUPLICATE KEY UPDATE
    parent_id = VALUES(parent_id),
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    route_path = VALUES(route_path),
    sort_no = VALUES(sort_no),
    visible = 1,
    status = 1,
    deleted = 0;

UPDATE sys_role_permission role_permission
JOIN sys_permission permission ON permission.id = role_permission.permission_id
SET role_permission.deleted = 1
WHERE permission.permission_code = 'erp:catalog';

UPDATE sys_permission
SET deleted = 1,
    status = 0
WHERE permission_code = 'erp:catalog';

INSERT INTO sys_role
    (role_code, role_name, built_in, status, remark)
VALUES
    ('SUPER_ADMIN', '超级管理员', 1, 1, '系统内置最高权限角色'),
    ('HR_ADMIN', '人事管理员', 1, 1, '维护员工、组织和岗位'),
    ('DEPT_MANAGER', '部门负责人', 1, 1, '查看并维护本部门员工'),
    ('EMPLOYEE', '普通员工', 1, 1, '查看本人信息')
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    built_in = 1,
    status = 1,
    remark = VALUES(remark),
    deleted = 0;

SET @super_admin_role_id := (
    SELECT id FROM sys_role WHERE role_code = 'SUPER_ADMIN' AND deleted = 0 LIMIT 1
);

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT @super_admin_role_id, permission.id
FROM sys_permission permission
WHERE permission.deleted = 0
  AND permission.status = 1
ON DUPLICATE KEY UPDATE
    deleted = 0;
