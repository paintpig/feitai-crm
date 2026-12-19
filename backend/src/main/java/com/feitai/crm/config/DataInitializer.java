package com.feitai.crm.config;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureOrganization("FEITAI", "南通飞泰科技", "COMPANY", 0L);
        long companyId = idOf("SELECT id FROM sys_org_unit WHERE org_code = 'FEITAI' AND deleted = 0");
        ensureOrganization("ADMIN", "综合管理部", "DEPARTMENT", companyId);
        ensureOrganization("PROD", "生产部", "DEPARTMENT", companyId);
        ensureOrganization("PUR", "采购部", "DEPARTMENT", companyId);
        ensureOrganization("SALES", "销售部", "DEPARTMENT", companyId);
        ensureOrganization("QA", "质量部", "DEPARTMENT", companyId);
        ensureOrganization("WH", "仓储部", "DEPARTMENT", companyId);
        ensureOrganization("EQ", "设备动力部", "DEPARTMENT", companyId);

        ensurePosition("ADMIN", "系统管理员", "P1");
        ensurePosition("HR", "人事专员", "P2");
        ensurePosition("MANAGER", "部门负责人", "P3");
        ensurePosition("STAFF", "普通员工", "P4");

        ensurePermission("dashboard:view", "工作台", "MENU", "/dashboard", 10);
        ensurePermission("personnel:catalog", "人员权限", "CATALOG", null, 20);
        long personnelCatalogId = permissionId("personnel:catalog");
        ensureChildPermission(personnelCatalogId, "employee:view", "员工档案", "MENU", "/employees", 210);
        ensureChildPermission(permissionId("employee:view"), "employee:edit", "维护员工", "ACTION", null, 211);
        ensureChildPermission(personnelCatalogId, "organization:view", "组织架构", "MENU", "/organizations", 220);
        ensureChildPermission(permissionId("organization:view"), "organization:edit", "维护组织", "ACTION", null, 221);
        ensureChildPermission(personnelCatalogId, "position:view", "岗位管理", "MENU", "/positions", 230);
        ensureChildPermission(permissionId("position:view"), "position:edit", "维护岗位", "ACTION", null, 231);
        ensureChildPermission(personnelCatalogId, "role:view", "角色管理", "MENU", "/roles", 240);
        ensureChildPermission(permissionId("role:view"), "role:edit", "维护角色", "ACTION", null, 241);
        ensureChildPermission(personnelCatalogId, "permission:view", "权限资源", "MENU", "/permissions", 250);
        ensureChildPermission(permissionId("permission:view"), "permission:edit", "维护权限", "ACTION", null, 251);
        ensureChildPermission(personnelCatalogId, "grant:view", "人员授权", "MENU", "/grants", 260);
        ensureChildPermission(permissionId("grant:view"), "grant:edit", "分配权限", "ACTION", null, 261);

        ensurePermission("master:view", "基础资料", "MENU", "/master-data", 100);
        ensureChildPermission(permissionId("master:view"), "master:edit", "维护基础资料", "ACTION", null, 101);
        ensurePermission("inventory:view", "库存中心", "MENU", "/inventory", 110);
        ensurePermission("warehouse:view", "仓库管理", "MENU", "/warehouse", 115);
        long warehouseViewId = permissionId("warehouse:view");
        ensureChildPermission(warehouseViewId, "warehouse:edit", "维护仓库业务", "ACTION", null, 116);
        ensurePermission("purchase:view", "采购管理", "MENU", "/purchase", 120);
        ensureChildPermission(permissionId("purchase:view"), "purchase:edit", "维护采购业务", "ACTION", null, 121);
        ensurePermission("production:view", "生产管理", "MENU", "/production", 130);
        ensureChildPermission(permissionId("production:view"), "production:edit", "维护生产业务", "ACTION", null, 131);
        ensurePermission("sales:view", "销售管理", "MENU", "/sales", 140);
        ensureChildPermission(permissionId("sales:view"), "sales:edit", "维护销售业务", "ACTION", null, 141);
        ensurePermission("equipment:view", "设备管理", "MENU", "/equipment", 150);
        ensureChildPermission(
                permissionId("equipment:view"),
                "equipment:edit",
                "维护设备业务",
                "ACTION",
                null,
                151);

        jdbc.update(
                "UPDATE sys_role_permission SET deleted = 1 WHERE permission_id IN " +
                        "(SELECT id FROM sys_permission WHERE permission_code = 'erp:catalog')");
        jdbc.update("UPDATE sys_permission SET deleted = 1 WHERE permission_code = 'erp:catalog'");

        ensureRole("SUPER_ADMIN", "超级管理员", "系统内置最高权限角色");
        ensureRole("HR_ADMIN", "人事管理员", "维护员工、组织和岗位");
        ensureRole("DEPT_MANAGER", "部门负责人", "查看并维护本部门员工");
        ensureRole("EMPLOYEE", "普通员工", "查看本人信息");

        long adminRoleId = idOf("SELECT id FROM sys_role WHERE role_code = 'SUPER_ADMIN' AND deleted = 0");
        jdbc.update(
                "INSERT INTO sys_role_permission (role_id, permission_id) " +
                        "SELECT ?, id FROM sys_permission WHERE deleted = 0 AND status = 1 " +
                        "ON DUPLICATE KEY UPDATE deleted = 0",
                adminRoleId);

        long adminPositionId = idOf("SELECT id FROM sys_position WHERE position_code = 'ADMIN' AND deleted = 0");
        long adminOrgId = idOf("SELECT id FROM sys_org_unit WHERE org_code = 'ADMIN' AND deleted = 0");
        long adminEmployeeId = ensureAdminEmployee(adminOrgId, adminPositionId);
        long adminUserId = ensureAdminUser(adminEmployeeId);

        Integer grants = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE user_id = ? AND role_id = ? AND deleted = 0",
                Integer.class,
                adminUserId,
                adminRoleId);
        if (grants == null || grants == 0) {
            jdbc.update(
                    "INSERT INTO sys_user_role " +
                            "(user_id, role_id, grant_org_id, data_scope_type, status) " +
                            "VALUES (?, ?, ?, 'ALL', 1)",
                    adminUserId,
                    adminRoleId,
                    companyId);
        }

        ensureSampleErpData(adminUserId);
    }

    private void ensureOrganization(String code, String name, String type, Long parentId) {
        List<Long> existingIds = jdbc.queryForList(
                "SELECT id FROM sys_org_unit WHERE org_code = ? AND deleted = 0",
                Long.class,
                code);
        if (!existingIds.isEmpty()) {
            jdbc.update(
                    "UPDATE sys_org_unit SET org_name = ?, org_type = ? WHERE id = ?",
                    name,
                    type,
                    existingIds.get(0));
            return;
        }
        jdbc.update(
                "INSERT INTO sys_org_unit " +
                        "(parent_id, org_code, org_name, org_type, tree_path, level_no, sort_no, status) " +
                        "VALUES (?, ?, ?, ?, '/', 1, 0, 1)",
                parentId,
                code,
                name,
                type);
        Long id = idOf("SELECT id FROM sys_org_unit WHERE org_code = '" + code + "' AND deleted = 0");
        int level = parentId == 0 ? 1 : jdbc.queryForObject(
                "SELECT level_no + 1 FROM sys_org_unit WHERE id = ?", Integer.class, parentId);
        String prefix = parentId == 0 ? "/" : jdbc.queryForObject(
                "SELECT tree_path FROM sys_org_unit WHERE id = ?", String.class, parentId);
        jdbc.update(
                "UPDATE sys_org_unit SET tree_path = ?, level_no = ? WHERE id = ?",
                prefix + id + "/",
                level,
                id);
    }

    private void ensurePosition(String code, String name, String level) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_position WHERE position_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count != null && count == 0) {
            jdbc.update(
                    "INSERT INTO sys_position (position_code, position_name, job_level, sort_no, status) " +
                            "VALUES (?, ?, ?, 0, 1)",
                    code,
                    name,
                    level);
        }
    }

    private void ensurePermission(
            String code, String name, String type, String routePath, int sort) {
        jdbc.update(
                "INSERT INTO sys_permission " +
                        "(parent_id, permission_code, permission_name, permission_type, route_path, sort_no, visible, status) " +
                        "VALUES (0, ?, ?, ?, ?, ?, 1, 1) " +
                        "ON DUPLICATE KEY UPDATE parent_id = 0, permission_name = VALUES(permission_name), " +
                        "permission_type = VALUES(permission_type), route_path = VALUES(route_path), " +
                        "sort_no = VALUES(sort_no), visible = 1, status = 1, deleted = 0",
                code,
                name,
                type,
                routePath,
                sort);
    }

    private long permissionId(String code) {
        return jdbc.queryForObject(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND deleted = 0",
                Long.class,
                code);
    }

    private void ensureChildPermission(
            long parentId,
            String code,
            String name,
            String type,
            String routePath,
            int sort) {
        jdbc.update(
                "INSERT INTO sys_permission " +
                        "(parent_id, permission_code, permission_name, permission_type, route_path, " +
                        "sort_no, visible, status) VALUES (?, ?, ?, ?, ?, ?, 1, 1) " +
                        "ON DUPLICATE KEY UPDATE parent_id = VALUES(parent_id), " +
                        "permission_name = VALUES(permission_name), permission_type = VALUES(permission_type), " +
                        "route_path = VALUES(route_path), sort_no = VALUES(sort_no), deleted = 0, status = 1",
                parentId,
                code,
                name,
                type,
                routePath,
                sort);
    }

    private void ensureRole(String code, String name, String remark) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_role WHERE role_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count != null && count == 0) {
            jdbc.update(
                    "INSERT INTO sys_role (role_code, role_name, built_in, status, remark) " +
                            "VALUES (?, ?, 1, 1, ?)",
                    code,
                    name,
                    remark);
        }
    }

    private long ensureAdminEmployee(long orgId, long positionId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM hr_employee WHERE employee_no = 'ADMIN001' AND deleted = 0",
                Long.class);
        long employeeId;
        if (ids.isEmpty()) {
            jdbc.update(
                    "INSERT INTO hr_employee " +
                            "(employee_no, full_name, gender, hire_date, employment_status) " +
                            "VALUES ('ADMIN001', '系统管理员', 'U', CURRENT_DATE, 'ACTIVE')");
            employeeId = idOf("SELECT id FROM hr_employee WHERE employee_no = 'ADMIN001' AND deleted = 0");
        } else {
            employeeId = ids.get(0);
        }
        Integer assignmentCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM hr_employee_assignment WHERE employee_id = ? AND primary_flag = 1 AND deleted = 0",
                Integer.class,
                employeeId);
        if (assignmentCount == null || assignmentCount == 0) {
            jdbc.update(
                    "INSERT INTO hr_employee_assignment " +
                            "(employee_id, org_id, position_id, primary_flag, effective_from, status) " +
                            "VALUES (?, ?, ?, 1, CURRENT_DATE, 1)",
                    employeeId,
                    orgId,
                    positionId);
        }
        return employeeId;
    }

    private long ensureAdminUser(long employeeId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0",
                Long.class);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbc.update(
                "INSERT INTO sys_user " +
                        "(employee_id, username, password_hash, account_type, status, must_change_password) " +
                        "VALUES (?, 'admin', ?, 'EMPLOYEE', 1, 1)",
                employeeId,
                passwordEncoder.encode("Admin@123456"));
        return idOf("SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0");
    }

    private void ensureSampleErpData(long adminUserId) {
        ensureCategory("RAW_MATERIAL", "原材料", 1);
        ensureCategory("AUXILIARY", "辅料", 1);
        ensureCategory("FINISHED_GOODS", "成品", 1);
        long rawCategoryId = idOf(
                "SELECT id FROM erp_material_category WHERE category_code = 'RAW_MATERIAL'");
        long auxiliaryCategoryId = idOf(
                "SELECT id FROM erp_material_category WHERE category_code = 'AUXILIARY'");
        long finishedCategoryId = idOf(
                "SELECT id FROM erp_material_category WHERE category_code = 'FINISHED_GOODS'");

        ensureMaterial("FT-RM-001", "阳极箔", "高压化成箔 450V", rawCategoryId, "RAW", "M",
                new BigDecimal("0.55"), BigDecimal.ZERO, new BigDecimal("10000"));
        ensureMaterial("FT-RM-002", "阴极箔", "低压腐蚀箔", rawCategoryId, "RAW", "M",
                new BigDecimal("0.32"), BigDecimal.ZERO, new BigDecimal("8000"));
        ensureMaterial("FT-AUX-001", "电解液", "高温长寿命电解液", auxiliaryCategoryId, "AUXILIARY", "L",
                new BigDecimal("28.00"), BigDecimal.ZERO, new BigDecimal("200"));
        ensureMaterial("FT-AUX-002", "铝壳", "450V-220uF 专用铝壳", auxiliaryCategoryId, "AUXILIARY", "PCS",
                new BigDecimal("0.18"), BigDecimal.ZERO, new BigDecimal("3000"));
        ensureMaterial("FT-AUX-003", "胶塞", "耐高温密封胶塞", auxiliaryCategoryId, "AUXILIARY", "PCS",
                new BigDecimal("0.06"), BigDecimal.ZERO, new BigDecimal("3000"));
        ensureMaterial("FT-FG-001", "铝电解电容器", "450V 220uF 105℃ 长寿命", finishedCategoryId,
                "FINISHED", "PCS", new BigDecimal("3.20"), new BigDecimal("8.60"), new BigDecimal("500"));

        ensureSupplier("SUP-FT-001", "南通华材电子材料有限公司", "张经理", "13800000001");
        ensureCustomer("CUS-FT-001", "上海联电设备有限公司", "李经理", "13900000001");
        ensureWarehouse("WH-FT-001", "飞泰主仓", "王仓管");

        long productId = idOf("SELECT id FROM erp_material WHERE material_code = 'FT-FG-001' AND deleted = 0");
        ensureBom(productId);
        long warehouseId = idOf(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001' AND deleted = 0");
        ensureLocation(warehouseId, "A-01-01", "原料库位 A-01-01");
        ensureOpeningStock(adminUserId, warehouseId);
        ensureEquipmentSampleData(adminUserId, warehouseId);
    }

    private void ensureCategory(String code, String name, int level) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_material_category WHERE category_code = ?",
                Integer.class,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_material_category " +
                            "(parent_id, category_code, category_name, level_no, status) VALUES (0, ?, ?, ?, 1)",
                    code,
                    name,
                    level);
        }
    }

    private void ensureMaterial(
            String code,
            String name,
            String specification,
            long categoryId,
            String type,
            String unit,
            BigDecimal cost,
            BigDecimal salePrice,
            BigDecimal safetyStock) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_material WHERE material_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_material " +
                            "(material_code, material_name, specification, category_id, material_type, unit_code, " +
                            "standard_cost, sale_price, safety_stock, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1)",
                    code,
                    name,
                    specification,
                    categoryId,
                    type,
                    unit,
                    cost,
                    salePrice,
                    safetyStock);
        }
    }

    private void ensureSupplier(String code, String name, String contact, String mobile) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_supplier WHERE supplier_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_supplier " +
                            "(supplier_code, supplier_name, contact_name, mobile, status) VALUES (?, ?, ?, ?, 1)",
                    code,
                    name,
                    contact,
                    mobile);
        }
    }

    private void ensureCustomer(String code, String name, String contact, String mobile) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_customer WHERE customer_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_customer " +
                            "(customer_code, customer_name, contact_name, mobile, credit_limit, status) " +
                            "VALUES (?, ?, ?, ?, 500000, 1)",
                    code,
                    name,
                    contact,
                    mobile);
        }
    }

    private void ensureWarehouse(String code, String name, String manager) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_warehouse WHERE warehouse_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_warehouse " +
                            "(warehouse_code, warehouse_name, manager_name, status) VALUES (?, ?, ?, 1)",
                    code,
                    name,
                    manager);
        }
    }

    private void ensureLocation(long warehouseId, String code, String name) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_location WHERE warehouse_id = ? AND location_code = ?",
                Integer.class,
                warehouseId,
                code);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO erp_location " +
                            "(warehouse_id, location_code, location_name, status) VALUES (?, ?, ?, 1)",
                    warehouseId,
                    code,
                    name);
        }
    }

    private void ensureBom(long productId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_bom WHERE bom_code = 'BOM-FT-FG-001-V1' AND deleted = 0",
                Integer.class);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update(
                "INSERT INTO erp_bom " +
                        "(bom_code, product_id, version_no, status, effective_date, remark) " +
                        "VALUES ('BOM-FT-FG-001-V1', ?, 'V1.0', 'ACTIVE', CURRENT_DATE, " +
                        "'南通飞泰 450V/220uF 标准BOM')",
                productId);
        long bomId = idOf("SELECT id FROM erp_bom WHERE bom_code = 'BOM-FT-FG-001-V1' AND deleted = 0");
        Object[][] items = {
                {"FT-RM-001", new BigDecimal("0.8"), new BigDecimal("2.0")},
                {"FT-RM-002", new BigDecimal("0.6"), new BigDecimal("2.0")},
                {"FT-AUX-001", new BigDecimal("0.002"), new BigDecimal("1.5")},
                {"FT-AUX-002", BigDecimal.ONE, new BigDecimal("1.0")},
                {"FT-AUX-003", BigDecimal.ONE, new BigDecimal("1.0")},
        };
        int sort = 1;
        for (Object[] item : items) {
            long materialId = idOf(
                    "SELECT id FROM erp_material WHERE material_code = ? AND deleted = 0",
                    item[0]);
            jdbc.update(
                    "INSERT INTO erp_bom_item " +
                            "(bom_id, material_id, quantity, loss_rate, sort_no) VALUES (?, ?, ?, ?, ?)",
                    bomId,
                    materialId,
                    item[1],
                    item[2],
                    sort++);
        }
    }

    private void ensureOpeningStock(long adminUserId, long warehouseId) {
        Object[][] stocks = {
                {"FT-RM-001", new BigDecimal("50000")},
                {"FT-RM-002", new BigDecimal("40000")},
                {"FT-AUX-001", new BigDecimal("100")},
                {"FT-AUX-002", new BigDecimal("3000")},
                {"FT-AUX-003", new BigDecimal("3000")},
                {"FT-FG-001", new BigDecimal("100")},
        };
        for (Object[] stock : stocks) {
            long materialId = idOf(
                    "SELECT id FROM erp_material WHERE material_code = ? AND deleted = 0",
                    stock[0]);
            Integer existing = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM inv_stock WHERE material_id = ? AND warehouse_id = ? " +
                            "AND location_id = 0 AND batch_no = ''",
                    Integer.class,
                    materialId,
                    warehouseId);
            if (existing != null && existing > 0) {
                continue;
            }
            BigDecimal quantity = (BigDecimal) stock[1];
            BigDecimal cost = jdbc.queryForObject(
                    "SELECT standard_cost FROM erp_material WHERE id = ?",
                    BigDecimal.class,
                    materialId);
            jdbc.update(
                    "INSERT INTO inv_stock " +
                            "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, unit_cost) " +
                            "VALUES (?, ?, 0, '', ?, 0, ?)",
                    materialId,
                    warehouseId,
                    quantity,
                    cost);
            jdbc.update(
                    "INSERT INTO inv_stock_log " +
                            "(biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no, " +
                            "quantity_change, balance_after, unit_cost, remark, created_by) " +
                            "VALUES ('OPENING', 'OPENING-20261211', 0, ?, ?, 0, '', ?, ?, ?, '系统期初库存', ?)",
                    materialId,
                    warehouseId,
                    quantity,
                    quantity,
                    cost,
                    adminUserId);
        }
    }

    private void ensureEquipmentSampleData(long adminUserId, long warehouseId) {
        long productionOrgId = idOf(
                "SELECT id FROM sys_org_unit WHERE org_code = 'PROD' AND deleted = 0");
        long workshopId = ensureWorkshop("WS-01", "电容器制造一车间", productionOrgId);
        long windingLineId = ensureProductionLine("L-DJ-01", "钉卷生产线", workshopId);
        long soakingLineId = ensureProductionLine("L-HJ-01", "含浸生产线", workshopId);
        long agingLineId = ensureProductionLine("L-LH-01", "老化分选线", workshopId);

        ensureEquipment(
                "EQ-DJ-01",
                "全自动钉卷机",
                "钉卷机",
                "DJ-300",
                workshopId,
                windingLineId,
                30,
                "王机修");
        ensureEquipment(
                "EQ-HJ-01",
                "真空含浸机",
                "含浸机",
                "HQ-50",
                workshopId,
                soakingLineId,
                45,
                "王机修");
        ensureEquipment(
                "EQ-LH-01",
                "老化烘箱",
                "老化柜",
                "LH-200",
                workshopId,
                agingLineId,
                60,
                "李机修");

        long locationId = idOf(
                "SELECT id FROM erp_location WHERE warehouse_id = ? AND location_code = 'A-01-01'",
                warehouseId);
        ensureSparePart(
                adminUserId,
                warehouseId,
                locationId,
                "SP-DJ-001",
                "钉卷机卷针",
                "钉卷机",
                "DJ-300 专用",
                "PCS",
                new BigDecimal("120.00"),
                new BigDecimal("5"),
                new BigDecimal("12"));
        ensureSparePart(
                adminUserId,
                warehouseId,
                locationId,
                "SP-HJ-001",
                "含浸缸密封圈",
                "含浸机",
                "耐电解液密封圈",
                "PCS",
                new BigDecimal("85.00"),
                new BigDecimal("4"),
                new BigDecimal("8"));
        ensureSparePart(
                adminUserId,
                warehouseId,
                locationId,
                "SP-LH-001",
                "老化柜温度传感器",
                "老化柜",
                "PT100 高温型",
                "PCS",
                new BigDecimal("180.00"),
                new BigDecimal("2"),
                new BigDecimal("4"));
    }

    private long ensureWorkshop(String code, String name, long orgId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM erp_workshop WHERE workshop_code = ?",
                Long.class,
                code);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbc.update(
                "INSERT INTO erp_workshop (workshop_code, workshop_name, org_id, status) " +
                        "VALUES (?, ?, ?, 1)",
                code,
                name,
                orgId);
        return idOf("SELECT id FROM erp_workshop WHERE workshop_code = ?", code);
    }

    private long ensureProductionLine(String code, String name, long workshopId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM erp_production_line WHERE line_code = ?",
                Long.class,
                code);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbc.update(
                "INSERT INTO erp_production_line (line_code, line_name, workshop_id, status) " +
                        "VALUES (?, ?, ?, 1)",
                code,
                name,
                workshopId);
        return idOf("SELECT id FROM erp_production_line WHERE line_code = ?", code);
    }

    private void ensureEquipment(
            String code,
            String name,
            String type,
            String specification,
            long workshopId,
            long lineId,
            int cycleDays,
            String manager) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_equipment WHERE equipment_code = ?",
                Integer.class,
                code);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update(
                "INSERT INTO erp_equipment " +
                        "(equipment_code, equipment_name, equipment_type, specification, " +
                        "maintenance_cycle_days, last_maintenance_date, manager_name, workshop_id, line_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, DATE_SUB(CURRENT_DATE, INTERVAL 10 DAY), ?, ?, ?, 1)",
                code,
                name,
                type,
                specification,
                cycleDays,
                manager,
                workshopId,
                lineId);
    }

    private void ensureSparePart(
            long adminUserId,
            long warehouseId,
            long locationId,
            String code,
            String name,
            String equipmentType,
            String specification,
            String unit,
            BigDecimal cost,
            BigDecimal safetyStock,
            BigDecimal openingQuantity) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eq_spare_part WHERE part_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count != null && count > 0) {
            return;
        }
        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM erp_material_category WHERE category_code = 'SPARE_PARTS'",
                Long.class);
        jdbc.update(
                "INSERT INTO erp_material " +
                        "(material_code, material_name, specification, category_id, material_type, " +
                        "unit_code, standard_cost, sale_price, safety_stock, status) " +
                        "VALUES (?, ?, ?, ?, 'AUXILIARY', ?, ?, 0, ?, 1)",
                code,
                name,
                specification,
                categoryId,
                unit,
                cost,
                safetyStock);
        long materialId = idOf(
                "SELECT id FROM erp_material WHERE material_code = ? AND deleted = 0",
                code);
        jdbc.update(
                "INSERT INTO eq_spare_part " +
                        "(part_code, part_name, material_id, spare_type, equipment_type, status) " +
                        "VALUES (?, ?, ?, 'MECHANICAL', ?, 1)",
                code,
                name,
                materialId,
                equipmentType);
        jdbc.update(
                "INSERT INTO inv_stock " +
                        "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, " +
                        "unit_cost, received_at) VALUES (?, ?, ?, 'SPARE', ?, 0, ?, CURRENT_TIMESTAMP(3))",
                materialId,
                warehouseId,
                locationId,
                openingQuantity,
                cost);
        jdbc.update(
                "INSERT INTO inv_stock_log " +
                        "(biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no, " +
                        "quantity_change, balance_after, unit_cost, remark, created_by) " +
                        "VALUES ('SPARE_OPENING', 'SPARE-OPENING-20261219', 0, ?, ?, ?, 'SPARE', ?, ?, ?, " +
                        "'设备备件期初库存', ?)",
                materialId,
                warehouseId,
                locationId,
                openingQuantity,
                openingQuantity,
                cost,
                adminUserId);
    }

    private long idOf(String sql) {
        Long id = jdbc.queryForObject(sql, Long.class);
        if (id == null) {
            throw new IllegalStateException("初始化数据失败");
        }
        return id;
    }

    private long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new IllegalStateException("初始化数据失败");
        }
        return id;
    }
}

