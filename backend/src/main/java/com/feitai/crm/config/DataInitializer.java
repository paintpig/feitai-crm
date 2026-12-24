package com.feitai.crm.config;

import java.math.BigDecimal;
import java.util.List;

import com.feitai.crm.mapper.DataInitializerMapper;
import com.feitai.crm.model.access.LoginUser;
import com.feitai.crm.security.PasswordPolicy;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class DataInitializer implements ApplicationRunner {

    private static final String EXAMPLE_BOOTSTRAP_PASSWORD =
            "replace-with-one-time-admin-password";

    private final DataInitializerMapper initializerMapper;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapAdminPassword;
    private final boolean sampleDataEnabled;

    public DataInitializer(
            DataInitializerMapper initializerMapper,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin-password:}") String bootstrapAdminPassword,
            @Value("${app.bootstrap.sample-data-enabled:false}") boolean sampleDataEnabled) {
        this.initializerMapper = initializerMapper;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapAdminPassword = bootstrapAdminPassword;
        this.sampleDataEnabled = sampleDataEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureOrganization("FEITAI", "南通飞泰科技", "COMPANY", 0L);
        long companyId = required(initializerMapper.findOrganizationId("FEITAI"));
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
        ensurePermission("quality:view", "质检管理", "MENU", "/quality", 160);
        long qualityViewId = permissionId("quality:view");
        ensureChildPermission(
                qualityViewId, "quality:edit", "维护质检业务", "ACTION", null, 161);
        ensureChildPermission(
                qualityViewId, "quality:approve", "审核放行质检单据", "ACTION", null, 162);

        initializerMapper.disableLegacyCatalogGrants();
        initializerMapper.disableLegacyCatalog();

        ensureRole("SUPER_ADMIN", "超级管理员", "系统内置最高权限角色");
        ensureRole("HR_ADMIN", "人事管理员", "维护员工、组织和岗位");
        ensureRole("DEPT_MANAGER", "部门负责人", "查看并维护本部门员工");
        ensureRole("EMPLOYEE", "普通员工", "查看本人信息");

        long adminRoleId = required(initializerMapper.findRoleId("SUPER_ADMIN"));
        initializerMapper.grantAllPermissions(adminRoleId);

        long adminPositionId = required(initializerMapper.findPositionId("ADMIN"));
        long adminOrgId = required(initializerMapper.findOrganizationId("ADMIN"));
        long adminEmployeeId = ensureAdminEmployee(adminOrgId, adminPositionId);
        long adminUserId = ensureAdminUser(adminEmployeeId);

        Integer grants = initializerMapper.countGrant(adminUserId, adminRoleId);
        if (grants == null || grants == 0) {
            initializerMapper.insertGrant(adminUserId, adminRoleId, companyId);
        }

        if (sampleDataEnabled) {
            ensureSampleErpData(adminUserId);
        }
    }

    private void ensureOrganization(String code, String name, String type, Long parentId) {
        List<Long> existingIds = initializerMapper.findOrganizationIds(code);
        if (!existingIds.isEmpty()) {
            initializerMapper.updateOrganization(existingIds.get(0), name, type);
            return;
        }
        initializerMapper.insertOrganization(parentId, code, name, type);
        Long id = required(initializerMapper.findOrganizationId(code));
        int level = parentId == 0 ? 1 : initializerMapper.findOrganizationNextLevel(parentId);
        String prefix = parentId == 0 ? "/" : initializerMapper.findOrganizationPath(parentId);
        initializerMapper.updateOrganizationPath(id, prefix + id + "/", level);
    }

    private void ensurePosition(String code, String name, String level) {
        Integer count = initializerMapper.countPosition(code);
        if (count != null && count == 0) {
            initializerMapper.insertPosition(code, name, level);
        }
    }

    private void ensurePermission(
            String code, String name, String type, String routePath, int sort) {
        initializerMapper.upsertPermission(code, name, type, routePath, sort);
    }

    private long permissionId(String code) {
        return required(initializerMapper.findPermissionId(code));
    }

    private void ensureChildPermission(
            long parentId,
            String code,
            String name,
            String type,
            String routePath,
            int sort) {
        initializerMapper.upsertChildPermission(parentId, code, name, type, routePath, sort);
    }

    private void ensureRole(String code, String name, String remark) {
        Integer count = initializerMapper.countRole(code);
        if (count != null && count == 0) {
            initializerMapper.insertRole(code, name, remark);
        }
    }

    private long ensureAdminEmployee(long orgId, long positionId) {
        List<Long> ids = initializerMapper.findAdminEmployees();
        long employeeId;
        if (ids.isEmpty()) {
            initializerMapper.insertAdminEmployee();
            employeeId = required(initializerMapper.findAdminEmployeeId());
        } else {
            employeeId = ids.get(0);
        }
        Integer assignmentCount = initializerMapper.countEmployeeAssignment(employeeId);
        if (assignmentCount == null || assignmentCount == 0) {
            initializerMapper.insertEmployeeAssignment(employeeId, orgId, positionId);
        }
        return employeeId;
    }

    private long ensureAdminUser(long employeeId) {
        LoginUser existing = initializerMapper.findAdminUser();
        if (existing != null) {
            long userId = existing.getId();
            if (PasswordPolicy.matchesLegacyDefault(existing.getPasswordHash(), passwordEncoder)) {
                initializerMapper.updateAdminPassword(
                        userId,
                        passwordEncoder.encode(requireBootstrapPassword()));
            }
            return userId;
        }
        initializerMapper.insertAdminUser(
                employeeId,
                passwordEncoder.encode(requireBootstrapPassword()));
        return required(initializerMapper.findAdminUserId());
    }

    private String requireBootstrapPassword() {
        if (!StringUtils.hasText(bootstrapAdminPassword)) {
            throw new IllegalStateException(
                    "首次创建或轮换管理员密码时必须配置 FEITAI_BOOTSTRAP_ADMIN_PASSWORD");
        }
        if (!PasswordPolicy.hasValidLength(bootstrapAdminPassword)) {
            throw new IllegalStateException("FEITAI_BOOTSTRAP_ADMIN_PASSWORD 长度必须为 12-72 位");
        }
        if (PasswordPolicy.isLegacyDefault(bootstrapAdminPassword)
                || EXAMPLE_BOOTSTRAP_PASSWORD.equals(bootstrapAdminPassword)) {
            throw new IllegalStateException("管理员一次性密码不能使用历史默认密码");
        }
        return bootstrapAdminPassword;
    }

    private void ensureSampleErpData(long adminUserId) {
        long anodeFoilCategoryId = required(initializerMapper.findCategoryId("01-01-01"));
        long cathodeFoilCategoryId = required(initializerMapper.findCategoryId("01-02-01"));
        long electrolyteCategoryId = required(initializerMapper.findCategoryId("01-05-04"));
        long aluminumCaseCategoryId = required(initializerMapper.findCategoryId("01-06-01"));
        long rubberPlugCategoryId = required(initializerMapper.findCategoryId("01-07-01"));
        long capacitorCategoryId = required(initializerMapper.findCategoryId("99-01-02"));

        ensureMaterial("1132.0HX100LH06065", "阳极箔", "高压化成箔 450V",
                anodeFoilCategoryId, "RAW", "M",
                new BigDecimal("0.55"), BigDecimal.ZERO, new BigDecimal("10000"));
        ensureMaterial("2GY50CL04-2065", "阴极箔", "低压腐蚀箔",
                cathodeFoilCategoryId, "RAW", "M",
                new BigDecimal("0.32"), BigDecimal.ZERO, new BigDecimal("8000"));
        ensureMaterial("5CP-01", "电解液", "高温长寿命电解液",
                electrolyteCategoryId, "AUXILIARY", "L",
                new BigDecimal("28.00"), BigDecimal.ZERO, new BigDecimal("200"));
        ensureMaterial("6080118AN", "铝壳", "450V-220uF 专用铝壳",
                aluminumCaseCategoryId, "AUXILIARY", "PCS",
                new BigDecimal("0.18"), BigDecimal.ZERO, new BigDecimal("3000"));
        ensureMaterial("7RP0732611", "胶塞", "耐高温密封胶塞",
                rubberPlugCategoryId, "AUXILIARY", "PCS",
                new BigDecimal("0.06"), BigDecimal.ZERO, new BigDecimal("3000"));
        ensureMaterial("RHS121M2G18303V1AZCZ30", "铝电解电容器",
                "450V 220uF 105℃ 长寿命", capacitorCategoryId,
                "FINISHED", "PCS", new BigDecimal("3.20"), new BigDecimal("8.60"), new BigDecimal("500"));

        ensureSupplier("SUP-FT-001", "南通华材电子材料有限公司", "HX",
                "张经理", "13800000001");
        ensureSupplier("SUP-GY-001", "惠州冠业电子有限公司", "GY",
                "李经理", "13800000002");
        ensureCustomer("CUS-FT-001", "上海联电设备有限公司", "李经理", "13900000001");
        ensureWarehouse("WH-FT-001", "飞泰主仓", "王仓管");

        long productId =
                required(initializerMapper.findMaterialId("RHS121M2G18303V1AZCZ30"));
        ensureBom(productId);
        long warehouseId = required(initializerMapper.findWarehouseId("WH-FT-001"));
        ensureLocation(warehouseId, "A-01-01", "原料库位 A-01-01");
        ensureOpeningStock(adminUserId, warehouseId);
        ensureEquipmentSampleData(adminUserId, warehouseId);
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
        Integer count = initializerMapper.countMaterial(code);
        if (count == null || count == 0) {
            initializerMapper.insertMaterial(
                    code, name, specification, categoryId, type, unit, cost, salePrice, safetyStock);
            initializerMapper.syncMaterialCompatibility(
                    required(initializerMapper.findMaterialId(code)));
        }
    }

    private void ensureSupplier(
            String code,
            String name,
            String materialCode,
            String contact,
            String mobile) {
        Integer count = initializerMapper.countSupplier(code);
        if (count == null || count == 0) {
            initializerMapper.insertSupplier(code, name, materialCode, contact, mobile);
        }
    }

    private void ensureCustomer(String code, String name, String contact, String mobile) {
        Integer count = initializerMapper.countCustomer(code);
        if (count == null || count == 0) {
            initializerMapper.insertCustomer(code, name, contact, mobile);
        }
    }

    private void ensureWarehouse(String code, String name, String manager) {
        Integer count = initializerMapper.countWarehouse(code);
        if (count == null || count == 0) {
            initializerMapper.insertWarehouse(code, name, manager);
        }
    }

    private void ensureLocation(long warehouseId, String code, String name) {
        Integer count = initializerMapper.countLocation(warehouseId, code);
        if (count == null || count == 0) {
            initializerMapper.insertLocation(warehouseId, code, name);
        }
    }

    private void ensureBom(long productId) {
        Integer count = initializerMapper.countBom();
        if (count != null && count > 0) {
            return;
        }
        initializerMapper.insertBom(productId);
        long bomId = required(initializerMapper.findBomId());
        Object[][] items = {
                {"1132.0HX100LH06065", new BigDecimal("0.8"), new BigDecimal("2.0")},
                {"2GY50CL04-2065", new BigDecimal("0.6"), new BigDecimal("2.0")},
                {"5CP-01", new BigDecimal("0.002"), new BigDecimal("1.5")},
                {"6080118AN", BigDecimal.ONE, new BigDecimal("1.0")},
                {"7RP0732611", BigDecimal.ONE, new BigDecimal("1.0")},
        };
        int sort = 1;
        for (Object[] item : items) {
            long materialId = required(initializerMapper.findMaterialId((String) item[0]));
            initializerMapper.insertBomItem(
                    bomId, materialId, (BigDecimal) item[1], (BigDecimal) item[2], sort++);
        }
    }

    private void ensureOpeningStock(long adminUserId, long warehouseId) {
        Object[][] stocks = {
                {"1132.0HX100LH06065", new BigDecimal("50000")},
                {"2GY50CL04-2065", new BigDecimal("40000")},
                {"5CP-01", new BigDecimal("100")},
                {"6080118AN", new BigDecimal("3000")},
                {"7RP0732611", new BigDecimal("3000")},
                {"RHS121M2G18303V1AZCZ30", new BigDecimal("100")},
        };
        for (Object[] stock : stocks) {
            long materialId = required(initializerMapper.findMaterialId((String) stock[0]));
            Integer existing = initializerMapper.countOpeningStock(materialId, warehouseId);
            if (existing != null && existing > 0) {
                continue;
            }
            BigDecimal quantity = (BigDecimal) stock[1];
            BigDecimal cost = initializerMapper.findStandardCost(materialId);
            initializerMapper.insertOpeningStock(materialId, warehouseId, quantity, cost);
            initializerMapper.insertOpeningStockLog(
                    materialId, warehouseId, quantity, cost, adminUserId);
        }
    }

    private void ensureEquipmentSampleData(long adminUserId, long warehouseId) {
        long productionOrgId = required(initializerMapper.findOrganizationId("PROD"));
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

        long locationId = required(initializerMapper.findLocationId(warehouseId, "A-01-01"));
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
        List<Long> ids = initializerMapper.findWorkshopIds(code);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        initializerMapper.insertWorkshop(code, name, orgId);
        return required(initializerMapper.findWorkshopId(code));
    }

    private long ensureProductionLine(String code, String name, long workshopId) {
        List<Long> ids = initializerMapper.findProductionLineIds(code);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        initializerMapper.insertProductionLine(code, name, workshopId);
        return required(initializerMapper.findProductionLineId(code));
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
        Integer count = initializerMapper.countEquipment(code);
        if (count != null && count > 0) {
            return;
        }
        initializerMapper.insertEquipment(
                code, name, type, specification, cycleDays, manager, workshopId, lineId);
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
        Integer count = initializerMapper.countSparePart(code);
        if (count != null && count > 0) {
            return;
        }
        Long categoryId = required(initializerMapper.findSubcategoryId("04-01"));
        initializerMapper.insertMaterial(
                code, name, specification, categoryId, "AUXILIARY", unit, cost, BigDecimal.ZERO, safetyStock);
        long materialId = required(initializerMapper.findMaterialId(code));
        initializerMapper.syncMaterialCompatibility(materialId);
        initializerMapper.insertSparePart(code, name, materialId, equipmentType);
        initializerMapper.insertSpareStock(materialId, warehouseId, locationId, openingQuantity, cost);
        initializerMapper.insertSpareStockLog(
                materialId, warehouseId, locationId, openingQuantity, cost, adminUserId);
    }

    private long required(Number value) {
        if (value == null) {
            throw new IllegalStateException("初始化数据失败");
        }
        return value.longValue();
    }
}

