package com.feitai.crm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.bootstrap.sample-data-enabled=true")
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class FeitaiCrmApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-password}")
    private String bootstrapAdminPassword;

    @BeforeEach
    void prepareAdminForBusinessTests() {
        jdbc.update(
                "UPDATE sys_user SET password_hash = ?, must_change_password = 0, " +
                        "failed_login_count = 0, " +
                        "locked_until = NULL WHERE username = 'admin'",
                passwordEncoder.encode(bootstrapAdminPassword));
    }

    @AfterEach
    void restoreAdminPasswordChangeRequirement() {
        jdbc.update(
                "UPDATE sys_user SET must_change_password = 1, failed_login_count = 0, " +
                        "locked_until = NULL WHERE username = 'admin'");
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permissionResourcesAreGroupedByModules() throws Exception {
        String adminToken = loginAdmin();
        JsonNode permissions = read(mockMvc.perform(get("/api/permissions")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());

        long personnelCatalogId = findIdByField(permissions, "permissionCode", "personnel:catalog");
        long employeeViewId = findIdByField(permissions, "permissionCode", "employee:view");
        long masterViewId = findIdByField(permissions, "permissionCode", "master:view");

        assertEquals(0, findNodeByField(permissions, "permissionCode", "master:view")
                .path("parentId").asLong());
        assertEquals(masterViewId, findNodeByField(permissions, "permissionCode", "master:edit")
                .path("parentId").asLong());
        assertEquals(personnelCatalogId, findNodeByField(permissions, "permissionCode", "employee:view")
                .path("parentId").asLong());
        assertEquals(employeeViewId, findNodeByField(permissions, "permissionCode", "employee:edit")
                .path("parentId").asLong());
    }

    @Test
    void completePersonnelPermissionFlow() throws Exception {
        String adminToken = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isArray())
                .andExpect(jsonPath("$.permissions[?(@ == 'employee:view')]").exists());

        JsonNode orgList = read(mockMvc.perform(get("/api/org-units")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long companyId = findIdByField(orgList, "orgCode", "FEITAI");

        Map<String, Object> orgBody = map(
                "parentId", companyId,
                "orgCode", "QA_" + suffix,
                "orgName", "质量保障部-" + suffix,
                "orgType", "DEPARTMENT",
                "sortNo", 90,
                "status", 1);
        JsonNode org = read(mockMvc.perform(post("/api/org-units")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(orgBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long orgId = org.get("id").asLong();

        Map<String, Object> positionBody = map(
                "positionCode", "QA_" + suffix,
                "positionName", "测试工程师-" + suffix,
                "jobLevel", "P2",
                "sortNo", 90,
                "status", 1);
        JsonNode position = read(mockMvc.perform(post("/api/positions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(positionBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long positionId = position.get("id").asLong();

        String username = "qa_" + suffix;
        String employeeNo = "QA" + suffix;
        Map<String, Object> employeeBody = map(
                "employeeNo", employeeNo,
                "fullName", "测试员工" + suffix,
                "gender", "U",
                "hireDate", "2026-12-05",
                "employmentStatus", "ACTIVE",
                "orgId", orgId,
                "positionId", positionId);
        JsonNode employee = read(mockMvc.perform(post("/api/employees")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(employeeBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").doesNotExist())
                .andReturn());
        long employeeId = employee.get("id").asLong();

        Map<String, Object> accountBody = map(
                "employeeId", employeeId,
                "username", username,
                "initialPassword", "User@2026!Fit",
                "status", 1);
        JsonNode account = read(mockMvc.perform(post("/api/accounts")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(accountBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn());
        long userId = account.get("id").asLong();

        Map<String, Object> roleBody = map(
                "roleCode", "QA_ROLE_" + suffix,
                "roleName", "测试角色-" + suffix,
                "builtIn", false,
                "status", 1,
                "remark", "自动化测试角色");
        JsonNode role = read(mockMvc.perform(post("/api/roles")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(roleBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long roleId = role.get("id").asLong();

        JsonNode permissionList = read(mockMvc.perform(get("/api/permissions")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        List<Long> permissionIds = new ArrayList<>();
        permissionIds.add(findIdByField(permissionList, "permissionCode", "dashboard:view"));
        permissionIds.add(findIdByField(permissionList, "permissionCode", "employee:view"));

        Map<String, Object> permissionBody = map("ids", permissionIds);
        mockMvc.perform(put("/api/roles/" + roleId + "/permissions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(permissionBody)))
                .andExpect(status().isNoContent());

        Map<String, Object> grant = map(
                "roleId", roleId,
                "grantOrgId", orgId,
                "dataScopeType", "ORG_TREE",
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        Map<String, Object> grantBody = map("grants", Arrays.asList(grant));
        mockMvc.perform(put("/api/grants/users/" + userId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(grantBody)))
                .andExpect(status().isNoContent());

        JsonNode dashboard = read(mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode organizationTree = dashboard.get("organizationDistributionTree");
        assertEquals("南通飞泰科技", organizationTree.get(0).get("name").asText());
        assertTrue(organizationTree.get(0).get("totalCount").asLong() >= 1);
        JsonNode createdOrg = findNodeById(organizationTree, "id", orgId);
        assertEquals(1, createdOrg.get("directCount").asLong());
        assertEquals(1, createdOrg.get("totalCount").asLong());

        String userToken = loginAndChangePassword(
                username, "User@2026!Fit", "User@2026!Safe");
        mockMvc.perform(get("/api/employees").header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.employeeNo == '" + employeeNo + "')]").exists());

        mockMvc.perform(get("/api/roles").header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/erp/master").header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void completeErpBusinessFlow() throws Exception {
        String adminToken = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        mockMvc.perform(get("/api/erp/master/materials")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());

        long rawMaterialId = findIdByField(
                master.get("materials"), "materialCode", "1132.0HX100LH06065");
        long productId = findIdByField(
                master.get("materials"), "materialCode", "RHS121M2G18303V1AZCZ30");
        long supplierId = findIdByField(master.get("suppliers"), "supplierCode", "SUP-FT-001");
        long customerId = findIdByField(master.get("customers"), "customerCode", "CUS-FT-001");
        long warehouseId = findIdByField(master.get("warehouses"), "warehouseCode", "WH-FT-001");
        long bomId = findIdByField(master.get("boms"), "bomCode", "BOM-FT-FG-001-V1");

        BigDecimal rawBefore = inventoryQuantity(adminToken, rawMaterialId, warehouseId);
        BigDecimal productBefore = inventoryQuantity(adminToken, productId, warehouseId);

        Map<String, Object> purchaseOrderBody = map(
                "supplierId", supplierId,
                "orderDate", "2026-12-11",
                "expectedDate", "2026-12-13",
                "remark", "ERP自动化测试采购",
                "items", Arrays.asList(map(
                        "materialId", rawMaterialId,
                        "quantity", 50,
                        "unitPrice", 0.55,
                        "remark", "补充阳极箔")));
        JsonNode purchaseOrder = read(mockMvc.perform(post("/api/erp/purchase/orders")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(purchaseOrderBody)))
                .andExpect(status().isCreated())
                .andReturn());

        Map<String, Object> receiptBody = map(
                "orderId", purchaseOrder.get("id").asLong(),
                "warehouseId", warehouseId,
                "receiptDate", "2026-12-11",
                "remark", "测试到货");
        JsonNode receipt = read(mockMvc.perform(post("/api/erp/purchase/receipts")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(receiptBody)))
                .andExpect(status().isCreated())
                .andReturn());

        mockMvc.perform(post("/api/erp/purchase/receipts/" + receipt.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                rawBefore.add(new BigDecimal("50")).compareTo(
                        inventoryQuantity(adminToken, rawMaterialId, warehouseId)),
                0);
        String receiptBatchNo = receipt.path("receiptNo").asText() + "-001";
        assertStockQualityState(
                receiptBatchNo, "PENDING", "50");
        passQualityInspection(
                adminToken,
                "IQC",
                receipt.path("receiptNo").asText(),
                "入库放行");
        assertStockQualityState(
                receiptBatchNo, "AVAILABLE", "0");

        Map<String, Object> workOrderBody = map(
                "productId", productId,
                "bomId", bomId,
                "plannedQuantity", 10,
                "startDate", "2026-12-11",
                "dueDate", "2026-12-12",
                "priority", "HIGH",
                "warehouseId", warehouseId,
                "remark", "ERP自动化测试工单");
        JsonNode workOrder = read(mockMvc.perform(post("/api/erp/production/work-orders")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(workOrderBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.materials.length()").value(5))
                .andReturn());
        long workOrderId = workOrder.get("id").asLong();

        mockMvc.perform(post("/api/erp/production/work-orders/" + workOrderId + "/release")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));
        mockMvc.perform(post("/api/erp/production/work-orders/" + workOrderId + "/issue")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        Map<String, Object> reportBody = map(
                "goodQuantity", 10,
                "defectQuantity", 0,
                "processName", "总装",
                "actionDate", "2026-12-11");
        mockMvc.perform(post("/api/erp/production/work-orders/" + workOrderId + "/report")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(reportBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        String productionBatchNo = "MO-TEST-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> finishBody = map(
                "goodQuantity", 10,
                "actionDate", "2026-12-11",
                "warehouseId", warehouseId,
                "batchNo", productionBatchNo);
        mockMvc.perform(post("/api/erp/production/work-orders/" + workOrderId + "/finish")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(finishBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertEquals(
                productBefore.add(new BigDecimal("10")).compareTo(
                        inventoryQuantity(adminToken, productId, warehouseId)),
                0);
        assertStockQualityState(
                productionBatchNo, "PENDING", "10");
        passQualityInspection(
                adminToken,
                "FQC",
                workOrder.path("workOrderNo").asText(),
                "放行");
        assertStockQualityState(
                productionBatchNo, "AVAILABLE", "0");

        Map<String, Object> salesOrderBody = map(
                "customerId", customerId,
                "orderDate", "2026-12-11",
                "deliveryDate", "2026-12-12",
                "remark", "ERP自动化测试销售",
                "items", Arrays.asList(map(
                        "materialId", productId,
                        "quantity", 4,
                        "unitPrice", 8.6,
                        "remark", "客户试用订单")));
        JsonNode salesOrder = read(mockMvc.perform(post("/api/erp/sales/orders")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(salesOrderBody)))
                .andExpect(status().isCreated())
                .andReturn());

        Map<String, Object> deliveryBody = map(
                "orderId", salesOrder.get("id").asLong(),
                "warehouseId", warehouseId,
                "deliveryDate", "2026-12-11",
                "remark", "测试出库");
        JsonNode delivery = read(mockMvc.perform(post("/api/erp/sales/deliveries")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(deliveryBody)))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(post("/api/erp/sales/deliveries/" + delivery.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "销售出库前必须完成 OQC 审核放行，当前仍有 1 条出库明细未放行"));
        passQualityInspection(
                adminToken,
                "OQC",
                delivery.path("deliveryNo").asText(),
                "放行");
        mockMvc.perform(post("/api/erp/sales/deliveries/" + delivery.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                productBefore.add(new BigDecimal("6")).compareTo(
                        inventoryQuantity(adminToken, productId, warehouseId)),
                0);

        Map<String, Object> returnBody = map(
                "deliveryId", delivery.get("id").asLong(),
                "warehouseId", warehouseId,
                "returnDate", "2026-12-11",
                "reason", "客户包装破损退回");
        JsonNode salesReturn = read(mockMvc.perform(post("/api/erp/sales/returns")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(returnBody)))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(post("/api/erp/sales/returns/" + salesReturn.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                productBefore.add(new BigDecimal("10")).compareTo(
                        inventoryQuantity(adminToken, productId, warehouseId)),
                0);

        mockMvc.perform(get("/api/erp/inventory/logs")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].bizType").exists());
        mockMvc.perform(get("/api/erp/production/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inProgress").isNumber());
    }

    @Test
    void p0WarehouseZonesAndStructuredLocationAreExposed() throws Exception {
        String adminToken = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        for (char zone = 'A'; zone <= 'J'; zone++) {
            findNodeByField(master.get("warehouses"), "warehouseCode", "WH-" + zone);
        }
        JsonNode hazardousWarehouse = findNodeByField(
                master.get("warehouses"), "warehouseCode", "WH-C");
        assertEquals("C", hazardousWarehouse.path("zoneCode").asText());
        assertEquals("HAZARDOUS", hazardousWarehouse.path("zoneType").asText());
        assertEquals("STRICT", hazardousWarehouse.path("controlLevel").asText());
        assertEquals(1, hazardousWarehouse.path("dualLockFlag").asInt());
        assertEquals(1, hazardousWarehouse.path("isolationFlag").asInt());

        long warehouseId = findIdByField(
                master.get("warehouses"), "warehouseCode", "WH-A");
        JsonNode location = read(mockMvc.perform(post("/api/erp/warehouse/locations")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "warehouseId", warehouseId,
                                "locationCode", "A-03-05-03-09",
                                "locationName", "A区03巷道05货架03层09位",
                                "controlLevel", "CONTROLLED",
                                "hazardousFlag", 0,
                                "isolationFlag", 0,
                                "lockRequiredFlag", 0,
                                "temperatureMin", 0,
                                "temperatureMax", 35,
                                "humidityMin", 0,
                                "humidityMax", 70,
                                "capacityQuantity", 12000,
                                "inventoryCycle", "MONTHLY",
                                "status", 1))))
                .andExpect(status().isCreated())
                .andReturn());
        assertEquals("A", location.path("zoneCode").asText());
        assertEquals("03", location.path("aisleNo").asText());
        assertEquals("05", location.path("rackNo").asText());
        assertEquals("03", location.path("levelNo").asText());
        assertEquals("09", location.path("binNo").asText());
        assertEquals("CONTROLLED", location.path("controlLevel").asText());
    }

    @Test
    void inventoryLogsAndSummariesUseCanonicalFieldsAndUnits() throws Exception {
        String adminToken = loginAdmin();
        JsonNode logs = read(mockMvc.perform(get("/api/erp/inventory/logs")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode openingLog = null;
        for (JsonNode row : records(logs)) {
            if ("OPENING".equals(row.path("bizType").asText())) {
                openingLog = row;
                break;
            }
        }
        assertNotNull(openingLog);
        assertTrue(openingLog.path("quantityChange").decimalValue().signum() > 0);
        assertTrue(openingLog.path("balanceAfter").decimalValue().signum() > 0);
        assertTrue(openingLog.path("unitCode").asText().length() > 0);

        mockMvc.perform(get("/api/erp/inventory/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialCount").isNumber())
                .andExpect(jsonPath("$.lowStockCount").isNumber())
                .andExpect(jsonPath("$.unitTotals").isArray())
                .andExpect(jsonPath("$.unitTotals[0].unitCode").isNotEmpty())
                .andExpect(jsonPath("$.unitTotals[0].quantity").isNumber());

        mockMvc.perform(get("/api/erp/warehouse/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialCount").isNumber())
                .andExpect(jsonPath("$.frozenMaterialCount").isNumber())
                .andExpect(jsonPath("$.unitTotals").isArray())
                .andExpect(jsonPath("$.unitTotals[0].unitCode").isNotEmpty());
    }

    @Test
    void completeWarehouseManagementFlow() throws Exception {
        String adminToken = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long rawMaterialId = findIdByField(
                master.get("materials"), "materialCode", "1132.0HX100LH06065");
        long warehouseId = findIdByField(master.get("warehouses"), "warehouseCode", "WH-FT-001");
        JsonNode balances = read(mockMvc.perform(get("/api/erp/warehouse/balances")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode source = findBalance(balances, rawMaterialId, warehouseId, null);
        long sourceLocationId = source.path("locationId").asLong();
        String sourceBatchNo = source.path("batchNo").asText();
        BigDecimal sourceQuantity = new BigDecimal(source.path("quantity").asText());
        BigDecimal sourceAvailable = new BigDecimal(source.path("availableQuantity").asText());

        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        JsonNode location = read(mockMvc.perform(post("/api/erp/warehouse/locations")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "warehouseId", warehouseId,
                                "locationCode", "TEST-" + suffix,
                                "locationName", "测试库位-" + suffix,
                                "status", 1))))
                .andExpect(status().isCreated())
                .andReturn());
        long targetLocationId = location.get("id").asLong();

        JsonNode freeze = read(mockMvc.perform(post("/api/erp/warehouse/freezes")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "stockId", source.path("id").asLong(),
                                "quantity", 5,
                                "freezeType", "MANUAL_LOCK",
                                "sourceNo", "TEST-QC-" + suffix,
                                "remark", "自动化测试冻结"))))
                .andExpect(status().isCreated())
                .andReturn());
        assertEquals(
                0,
                sourceAvailable.subtract(new BigDecimal("5")).compareTo(
                        balanceAvailable(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        mockMvc.perform(post("/api/erp/warehouse/freezes/" + freeze.get("id").asLong() + "/unfreeze")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "quantity", 2,
                                "remark", "自动化测试部分解冻"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.quantity").value(3));
        assertEquals(
                0,
                sourceAvailable.subtract(new BigDecimal("3")).compareTo(
                        balanceAvailable(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        mockMvc.perform(post("/api/erp/warehouse/freezes/" + freeze.get("id").asLong() + "/unfreeze")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "quantity", 3,
                                "remark", "自动化测试剩余解冻"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"));
        assertEquals(
                0,
                sourceAvailable.compareTo(
                        balanceAvailable(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        JsonNode transfer = read(mockMvc.perform(post("/api/erp/warehouse/transfers")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "transferDate", "2026-12-16",
                                "fromWarehouseId", warehouseId,
                                "toWarehouseId", warehouseId,
                                "remark", "自动化测试调拨",
                                "items", Arrays.asList(map(
                                        "materialId", rawMaterialId,
                                        "fromLocationId", sourceLocationId,
                                        "toLocationId", targetLocationId,
                                        "batchNo", sourceBatchNo,
                                        "quantity", 2))))))
                .andExpect(status().isCreated())
                .andReturn());
        long transferId = transfer.get("id").asLong();
        mockMvc.perform(post("/api/erp/warehouse/transfers/" + transferId + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                0,
                new BigDecimal("2").compareTo(
                        balanceQuantity(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                targetLocationId,
                                sourceBatchNo)));
        assertEquals(
                0,
                sourceQuantity.subtract(new BigDecimal("2")).compareTo(
                        balanceQuantity(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        mockMvc.perform(post("/api/erp/warehouse/transfers/" + transferId + "/reverse")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map("reason", "自动化测试冲销"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVERSED"));
        assertEquals(
                0,
                sourceQuantity.compareTo(
                        balanceQuantity(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        JsonNode check = read(mockMvc.perform(post("/api/erp/warehouse/checks")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "checkDate", "2026-12-16",
                                "warehouseId", warehouseId,
                                "remark", "自动化测试盘点"))))
                .andExpect(status().isCreated())
                .andReturn());
        long checkId = check.get("id").asLong();
        List<Map<String, Object>> countedItems = new ArrayList<>();
        BigDecimal previousBook = BigDecimal.ZERO;
        for (JsonNode item : check.get("items")) {
            BigDecimal book = new BigDecimal(item.path("bookQuantity").asText());
            BigDecimal actual = book;
            if (item.path("materialId").asLong() == rawMaterialId
                    && item.path("locationId").asLong() == sourceLocationId) {
                actual = book.add(BigDecimal.ONE);
                previousBook = book;
            }
            countedItems.add(map(
                    "id", item.path("id").asLong(),
                    "actualQuantity", actual,
                    "remark", "自动化盘点"));
        }
        mockMvc.perform(put("/api/erp/warehouse/checks/" + checkId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "submit", true,
                                "items", countedItems))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        mockMvc.perform(post("/api/erp/warehouse/checks/" + checkId + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                0,
                previousBook.add(BigDecimal.ONE).compareTo(
                        balanceQuantity(
                                adminToken,
                                rawMaterialId,
                                warehouseId,
                                sourceLocationId,
                                sourceBatchNo)));

        JsonNode adjustment = read(mockMvc.perform(post("/api/erp/warehouse/adjustments")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "adjustDate", "2026-12-16",
                                "remark", "自动化测试手工调整",
                                "items", Arrays.asList(map(
                                        "materialId", rawMaterialId,
                                        "warehouseId", warehouseId,
                                        "locationId", sourceLocationId,
                                        "batchNo", sourceBatchNo,
                                        "quantity", 1,
                                        "unitCost", 0.55,
                                        "remark", "盘盈补录"))))))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(post("/api/erp/warehouse/adjustments/" + adjustment.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));

        JsonNode otherIo = read(mockMvc.perform(post("/api/erp/warehouse/other-io")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "ioType", "SCRAP_OUT",
                                "businessDate", "2026-12-16",
                                "remark", "自动化库存不足测试",
                                "items", Arrays.asList(map(
                                        "materialId", rawMaterialId,
                                        "warehouseId", warehouseId,
                                        "locationId", sourceLocationId,
                                        "batchNo", sourceBatchNo,
                                        "quantity", 999999999,
                                        "unitCost", 0.55))))))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(post("/api/erp/warehouse/other-io/" + otherIo.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/erp/warehouse/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockLineCount").isNumber());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void warehouseFifoAndTransferRollbackAreAtomic() throws Exception {
        String adminToken = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long materialId = findIdByField(
                master.get("materials"), "materialCode", "1132.0HX100LH06065");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String warehouseCode = "TST-" + suffix;
        Long testWarehouseId = null;
        Long testOtherIoId = null;
        Long testTransferId = null;

        try {
        jdbc.update(
                "INSERT INTO erp_warehouse " +
                        "(warehouse_code, warehouse_name, manager_name, status, deleted) " +
                        "VALUES (?, ?, '自动化测试', 1, 0)",
                warehouseCode,
                "仓库测试-" + suffix);
        long warehouseId = jdbc.queryForObject(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = ?",
                Long.class,
                warehouseCode);
        testWarehouseId = warehouseId;
        jdbc.update(
                "INSERT INTO erp_location " +
                        "(warehouse_id, location_code, location_name, status) VALUES (?, ?, ?, 1)",
                warehouseId,
                "T-" + suffix,
                "目标库位-" + suffix);
        long targetLocationId = jdbc.queryForObject(
                "SELECT id FROM erp_location WHERE warehouse_id = ? AND location_code = ?",
                Long.class,
                warehouseId,
                "T-" + suffix);

        jdbc.update(
                "INSERT INTO inv_stock " +
                        "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, " +
                        "unit_cost, received_at) VALUES (?, ?, 0, ?, 2, 0, 0.5, '2026-12-01 08:00:00')",
                materialId,
                warehouseId,
                "OLD");
        jdbc.update(
                "INSERT INTO inv_stock " +
                        "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, " +
                        "unit_cost, received_at) VALUES (?, ?, 0, ?, 3, 0, 0.5, '2026-12-02 08:00:00')",
                materialId,
                warehouseId,
                "NEW");

        JsonNode fifoOut = read(mockMvc.perform(post("/api/erp/warehouse/other-io")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "ioType", "SAMPLE_OUT",
                                "businessDate", "2026-12-16",
                                "remark", "自动化 FIFO 出库",
                                "items", Arrays.asList(map(
                                        "materialId", materialId,
                                        "warehouseId", warehouseId,
                                        "quantity", 3,
                                        "unitCost", 0.5))))))
                .andExpect(status().isCreated())
                .andReturn());
        testOtherIoId = fifoOut.get("id").asLong();
        mockMvc.perform(post("/api/erp/warehouse/other-io/" + fifoOut.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        balanceQuantity(adminToken, materialId, warehouseId, 0, "OLD")));
        assertEquals(
                0,
                new BigDecimal("2").compareTo(
                        balanceQuantity(adminToken, materialId, warehouseId, 0, "NEW")));

        jdbc.update(
                "INSERT INTO inv_stock " +
                        "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, " +
                        "unit_cost, received_at) VALUES (?, ?, 0, 'ROLLBACK', 10, 0, 0.5, CURRENT_TIMESTAMP(3))",
                materialId,
                warehouseId);
        JsonNode transfer = read(mockMvc.perform(post("/api/erp/warehouse/transfers")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "transferDate", "2026-12-16",
                                "fromWarehouseId", warehouseId,
                                "toWarehouseId", warehouseId,
                                "remark", "自动化调拨回滚",
                                "items", Arrays.asList(
                                        map(
                                                "materialId", materialId,
                                                "fromLocationId", 0,
                                                "toLocationId", targetLocationId,
                                                "batchNo", "ROLLBACK",
                                                "quantity", 10),
                                        map(
                                                "materialId", materialId,
                                                "fromLocationId", 0,
                                                "toLocationId", targetLocationId,
                                                "batchNo", "ROLLBACK",
                                                "quantity", 10))))))
                .andExpect(status().isCreated())
                .andReturn());
        testTransferId = transfer.get("id").asLong();
        mockMvc.perform(post("/api/erp/warehouse/transfers/" + transfer.get("id").asLong() + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());
        assertEquals(
                0,
                new BigDecimal("10").compareTo(
                        balanceQuantity(adminToken, materialId, warehouseId, 0, "ROLLBACK")));
        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        balanceQuantity(
                                adminToken,
                                materialId,
                                warehouseId,
                                targetLocationId,
                                "ROLLBACK")));
        } finally {
            if (testOtherIoId != null) {
                jdbc.update("DELETE FROM wh_other_io_item WHERE io_id = ?", testOtherIoId);
                jdbc.update("DELETE FROM wh_other_io_main WHERE id = ?", testOtherIoId);
            }
            if (testTransferId != null) {
                jdbc.update("DELETE FROM wh_transfer_item WHERE transfer_id = ?", testTransferId);
                jdbc.update("DELETE FROM wh_transfer_main WHERE id = ?", testTransferId);
            }
            if (testWarehouseId != null) {
                jdbc.update("DELETE FROM inv_stock_log WHERE warehouse_id = ?", testWarehouseId);
                jdbc.update("DELETE FROM inv_stock WHERE warehouse_id = ?", testWarehouseId);
                jdbc.update("DELETE FROM erp_location WHERE warehouse_id = ?", testWarehouseId);
                jdbc.update("DELETE FROM erp_warehouse WHERE id = ?", testWarehouseId);
            }
        }
    }

    @Test
    @WithMockUser(authorities = "inventory:view")
    void warehousePermissionIsRequired() throws Exception {
        mockMvc.perform(get("/api/erp/warehouse/summary"))
                .andExpect(status().isForbidden());
    }

    @Test
    void completeEquipmentManagementFlow() throws Exception {
        String adminToken = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        mockMvc.perform(get("/api/erp/equipment/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDevices").isNumber())
                .andExpect(jsonPath("$.openDowntime").isNumber());

        JsonNode devices = read(mockMvc.perform(get("/api/erp/equipment/devices")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode equipment = findNodeByField(devices, "equipmentCode", "EQ-DJ-01");
        long equipmentId = equipment.get("id").asLong();

        JsonNode templates = read(mockMvc.perform(get("/api/erp/equipment/check-templates")
                        .queryParam("equipmentId", String.valueOf(equipmentId))
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").isNumber())
                .andReturn());
        long templateId = templates.get(0).get("id").asLong();

        JsonNode check = read(mockMvc.perform(post("/api/erp/equipment/checks")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "equipmentId", equipmentId,
                                "checkDate", LocalDate.now().toString(),
                                "checker", "自动化点检员",
                                "autoCreateOrder", true,
                                "remark", "设备模块自动化测试",
                                "items", Arrays.asList(map(
                                        "templateId", templateId,
                                        "result", "NG",
                                        "abnormalDescription", "测试发现异常"))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ngCount").value(1))
                .andReturn());
        assertEquals(1, check.get("ngCount").asInt());
        assertTrue(!check.path("confirmedAt").isNull());
        mockMvc.perform(post("/api/erp/equipment/checks")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "equipmentId", equipmentId,
                                "checkDate", LocalDate.now().toString(),
                                "checker", "自动化点检员",
                                "autoCreateOrder", true,
                                "items", Arrays.asList(map(
                                        "templateId", templateId,
                                        "result", "OK"))))))
                .andExpect(status().isConflict());

        Long downtimeId = jdbc.queryForObject(
                "SELECT id FROM eq_downtime WHERE equipment_id = ? AND status = 'OPEN'",
                Long.class,
                equipmentId);
        Long maintenanceId = jdbc.queryForObject(
                "SELECT id FROM eq_maintenance WHERE equipment_id = ? AND status = 'PENDING'",
                Long.class,
                equipmentId);
        assertEquals(3, jdbc.queryForObject(
                "SELECT status FROM erp_equipment WHERE id = ?",
                Integer.class,
                equipmentId));
        mockMvc.perform(post("/api/erp/equipment/maintenances/" + maintenanceId + "/start")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        assertEquals(3, jdbc.queryForObject(
                "SELECT status FROM erp_equipment WHERE id = ?",
                Integer.class,
                equipmentId));
        mockMvc.perform(put("/api/erp/equipment/devices/" + equipmentId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "equipmentCode", equipment.path("equipmentCode").asText(),
                                "equipmentName", equipment.path("equipmentName").asText(),
                                "equipmentType", equipment.path("equipmentType").asText(),
                                "specification", equipment.path("specification").asText(),
                                "manufacturer", equipment.path("manufacturer").isNull()
                                        ? null : equipment.path("manufacturer").asText(),
                                "purchaseDate", equipment.path("purchaseDate").isNull()
                                        ? null : equipment.path("purchaseDate").asText(),
                                "maintenanceCycleDays", equipment.path("maintenanceCycleDays").asInt(30),
                                "managerName", equipment.path("managerName").isNull()
                                        ? null : equipment.path("managerName").asText(),
                                "workshopId", equipment.path("workshopId").asLong(),
                                "lineId", equipment.path("lineId").asLong(),
                                "status", 1,
                                "remark", equipment.path("remark").isNull()
                                        ? null : equipment.path("remark").asText()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(3));

        mockMvc.perform(post("/api/erp/equipment/maintenances/" + maintenanceId + "/complete")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "checker", "自动化验收员",
                                "result", "PASS",
                                "costAmount", 0,
                                "content", "异常已排除"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertEquals("CLOSED", jdbc.queryForObject(
                "SELECT status FROM eq_downtime WHERE id = ?",
                String.class,
                downtimeId));
        assertEquals(1, jdbc.queryForObject(
                "SELECT status FROM erp_equipment WHERE id = ?",
                Integer.class,
                equipmentId));
        mockMvc.perform(post("/api/erp/equipment/maintenances")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "equipmentId", equipmentId,
                                "downtimeId", downtimeId,
                                "maintenanceType", "FAULT",
                                "content", "已关闭停机不能再建维保"))))
                .andExpect(status().isConflict());

        JsonNode parts = read(mockMvc.perform(get("/api/erp/equipment/spare-parts")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode part = findNodeByField(parts, "partCode", "SP-DJ-001");
        long sparePartId = part.get("id").asLong();
        long materialId = part.get("materialId").asLong();
        JsonNode references = read(mockMvc.perform(get("/api/erp/equipment/references")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long warehouseId = findIdByField(references.get("warehouses"), "warehouseCode", "WH-FT-001");
        BigDecimal beforeInbound = inventoryQuantity(adminToken, materialId, warehouseId);

        JsonNode inbound = read(mockMvc.perform(post("/api/erp/equipment/spare-inbounds")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "inboundDate", LocalDate.now().toString(),
                                "sourceType", "MANUAL",
                                "sourceNo", "TEST-" + suffix,
                                "remark", "设备备件自动化入库",
                                "items", Arrays.asList(map(
                                        "sparePartId", sparePartId,
                                        "warehouseId", warehouseId,
                                        "locationId", 0,
                                        "quantity", 3,
                                        "unitCost", 125))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn());
        long inboundId = inbound.get("id").asLong();
        mockMvc.perform(post("/api/erp/equipment/spare-inbounds/" + inboundId + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                0,
                beforeInbound.add(new BigDecimal("3"))
                        .compareTo(inventoryQuantity(adminToken, materialId, warehouseId)));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_IN' AND biz_id = ?",
                Integer.class,
                inboundId));

        JsonNode issue = read(mockMvc.perform(post("/api/erp/equipment/spare-issues")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "equipmentId", equipmentId,
                                "maintenanceId", maintenanceId,
                                "issueDate", LocalDate.now().toString(),
                                "requester", "自动化领用人",
                                "remark", "设备备件自动化领用",
                                "items", Arrays.asList(map(
                                        "sparePartId", sparePartId,
                                        "warehouseId", warehouseId,
                                        "quantity", 2))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn());
        long issueId = issue.get("id").asLong();
        String issueNo = issue.get("issueNo").asText();
        BigDecimal costBeforeIssue = jdbc.queryForObject(
                "SELECT cost_amount FROM eq_maintenance WHERE id = ?",
                BigDecimal.class,
                maintenanceId);
        mockMvc.perform(post("/api/erp/equipment/spare-issues/" + issueId + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
        assertEquals(
                0,
                beforeInbound.add(BigDecimal.ONE)
                        .compareTo(inventoryQuantity(adminToken, materialId, warehouseId)));
        assertTrue(jdbc.queryForObject(
                "SELECT cost_amount FROM eq_maintenance WHERE id = ?",
                BigDecimal.class,
                maintenanceId).compareTo(costBeforeIssue) > 0);
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_OUT' AND biz_no = ?",
                Integer.class,
                issueNo));

        mockMvc.perform(post("/api/erp/equipment/spare-issues/" + issueId + "/reverse")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVERSED"));
        assertEquals(
                0,
                beforeInbound.add(new BigDecimal("3"))
                        .compareTo(inventoryQuantity(adminToken, materialId, warehouseId)));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_RETURN' AND biz_id = ?",
                Integer.class,
                issueId));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_RETURN' " +
                        "AND biz_id = ? AND batch_no = 'SPARE_RETURN'",
                Integer.class,
                issueId));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void spareIssueInsufficientStockKeepsDraftAndStock() throws Exception {
        String adminToken = loginAdmin();
        JsonNode devices = read(mockMvc.perform(get("/api/erp/equipment/devices")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long equipmentId = findIdByField(devices, "equipmentCode", "EQ-DJ-01");
        JsonNode parts = read(mockMvc.perform(get("/api/erp/equipment/spare-parts")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode part = findNodeByField(parts, "partCode", "SP-DJ-001");
        long sparePartId = part.get("id").asLong();
        long materialId = part.get("materialId").asLong();
        JsonNode references = read(mockMvc.perform(get("/api/erp/equipment/references")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long warehouseId = findIdByField(references.get("warehouses"), "warehouseCode", "WH-FT-001");
        BigDecimal beforeIssue = inventoryQuantity(adminToken, materialId, warehouseId);
        Long issueId = null;

        try {
            JsonNode issue = read(mockMvc.perform(post("/api/erp/equipment/spare-issues")
                            .header("Authorization", bearer(adminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(map(
                                    "equipmentId", equipmentId,
                                    "issueDate", LocalDate.now().toString(),
                                    "requester", "库存回滚测试",
                                    "items", Arrays.asList(map(
                                            "sparePartId", sparePartId,
                                            "warehouseId", warehouseId,
                                            "quantity", 999999999))))))
                    .andExpect(status().isCreated())
                    .andReturn());
            issueId = issue.get("id").asLong();
            mockMvc.perform(post("/api/erp/equipment/spare-issues/" + issueId + "/post")
                            .header("Authorization", bearer(adminToken)))
                    .andExpect(status().isConflict());

            assertEquals("DRAFT", jdbc.queryForObject(
                    "SELECT status FROM eq_spare_issue WHERE id = ?",
                    String.class,
                    issueId));
            assertEquals(
                    0,
                    beforeIssue.compareTo(inventoryQuantity(adminToken, materialId, warehouseId)));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_OUT' AND biz_id = ?",
                    Integer.class,
                    issueId));
        } finally {
            if (issueId != null) {
                jdbc.update("DELETE FROM eq_spare_issue_item WHERE issue_id = ?", issueId);
                jdbc.update("DELETE FROM eq_spare_issue WHERE id = ?", issueId);
            }
        }
    }

    @Test
    void disabledSpareMaterialCannotBePostedFromDraftInbound() throws Exception {
        String adminToken = loginAdmin();
        JsonNode parts = read(mockMvc.perform(get("/api/erp/equipment/spare-parts")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode part = findNodeByField(parts, "partCode", "SP-DJ-001");
        long sparePartId = part.get("id").asLong();
        long materialId = part.get("materialId").asLong();
        JsonNode references = read(mockMvc.perform(get("/api/erp/equipment/references")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long warehouseId = findIdByField(references.get("warehouses"), "warehouseCode", "WH-FT-001");

        JsonNode inbound = read(mockMvc.perform(post("/api/erp/equipment/spare-inbounds")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "sourceType", "MANUAL",
                                "remark", "停用物料过账校验",
                                "items", Arrays.asList(map(
                                        "sparePartId", sparePartId,
                                        "warehouseId", warehouseId,
                                        "locationId", 0,
                                        "quantity", 1,
                                        "unitCost", 10))))))
                .andExpect(status().isCreated())
                .andReturn());
        long inboundId = inbound.get("id").asLong();
        jdbc.update(
                "UPDATE md_material SET is_deleted = 1, is_valid = 0 WHERE id = ?",
                materialId);

        mockMvc.perform(post("/api/erp/equipment/spare-inbounds/" + inboundId + "/post")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest());
        assertEquals("DRAFT", jdbc.queryForObject(
                "SELECT status FROM eq_spare_inbound WHERE id = ?",
                String.class,
                inboundId));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock_log WHERE biz_type = 'SPARE_IN' AND biz_id = ?",
                Integer.class,
                inboundId));
    }

    @Test
    @WithMockUser(authorities = "inventory:view")
    void equipmentPermissionIsRequired() throws Exception {
        mockMvc.perform(get("/api/erp/equipment/summary"))
                .andExpect(status().isForbidden());
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).get("token").asText();
    }

    private ResultActions reportProduction(
            String token,
            long workOrderId,
            String processName,
            int quantity) throws Exception {
        return mockMvc.perform(post("/api/erp/production/work-orders/" + workOrderId + "/report")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(map(
                        "goodQuantity", quantity,
                        "processName", processName))));
    }

    private JsonNode passQualityInspection(
            String token,
            String stage,
            String sourceNo,
            String releaseAction) throws Exception {
        JsonNode references = read(mockMvc.perform(get("/api/erp/quality/references")
                        .header("Authorization", bearer(token))
                        .param("stage", stage)
                        .param("keyword", sourceNo))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode source = findNodeByField(references.get("sources"), "sourceNo", sourceNo);
        JsonNode inspection = read(mockMvc.perform(post("/api/erp/quality/inspections/" + stage)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "sourceOptionId", source.path("id").asLong(),
                                "sampleQty", 1))))
                .andExpect(status().isCreated())
                .andReturn());
        long inspectionId = inspection.path("id").asLong();
        for (JsonNode item : inspection.path("items")) {
            inspection = read(mockMvc.perform(post(
                                    "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                            + "/judge/" + item.path("id").asLong())
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(map(
                                    "measuredValue", "自动化验收合格"))))
                    .andExpect(status().isOk())
                    .andReturn());
        }
        inspection = read(mockMvc.perform(post(
                                "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                        + "/conclude")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        if (releaseAction != null) {
            inspection = read(mockMvc.perform(post(
                                    "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                            + "/review")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(map(
                                    "action", releaseAction,
                                    "remark", "自动化验收放行"))))
                    .andExpect(status().isOk())
                    .andReturn());
        }
        return inspection;
    }

    private String loginAdmin() throws Exception {
        return login("admin", bootstrapAdminPassword);
    }

    private String loginAndChangePassword(
            String username,
            String currentPassword,
            String newPassword) throws Exception {
        String initialToken = login(username, currentPassword);
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(initialToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "currentPassword", currentPassword,
                                "newPassword", newPassword))))
                .andExpect(status().isNoContent());
        return login(username, newPassword);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private long findIdByField(JsonNode list, String field, String value) {
        return findNodeByField(list, field, value).path("id").asLong();
    }

    private JsonNode findNodeByField(JsonNode list, String field, String value) {
        for (JsonNode item : records(list)) {
            if (value.equals(item.path(field).asText())) {
                return item;
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private JsonNode findNodeById(JsonNode list, String field, long value) {
        for (JsonNode item : records(list)) {
            if (item.path(field).asLong() == value) {
                return item;
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private BigDecimal inventoryQuantity(String token, long materialId, long warehouseId)
            throws Exception {
        JsonNode inventory = read(mockMvc.perform(get("/api/erp/inventory")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode row : records(inventory)) {
            if (row.path("materialId").asLong() == materialId
                    && row.path("warehouseId").asLong() == warehouseId) {
                total = total.add(new BigDecimal(row.path("quantity").asText()));
            }
        }
        return total;
    }

    private void assertStockQualityState(
            String batchNo,
            String expectedStatus,
            String expectedLockedQuantity) {
        Map<String, Object> stock = jdbc.queryForMap(
                "SELECT quality_status, locked_quantity FROM inv_stock "
                        + "WHERE batch_no = ? "
                        + "ORDER BY id LIMIT 1",
                batchNo);
        assertEquals(expectedStatus, stock.get("quality_status"));
        assertEquals(
                0,
                new BigDecimal(expectedLockedQuantity).compareTo(
                        new BigDecimal(stock.get("locked_quantity").toString())));
    }

    private BigDecimal balanceQuantity(
            String token,
            long materialId,
            long warehouseId,
            long locationId,
            String batchNo) throws Exception {
        JsonNode row = findBalanceRow(token, materialId, warehouseId, locationId, batchNo);
        return row == null ? BigDecimal.ZERO : new BigDecimal(row.path("quantity").asText());
    }

    private BigDecimal balanceAvailable(
            String token,
            long materialId,
            long warehouseId,
            long locationId,
            String batchNo) throws Exception {
        JsonNode row = findBalanceRow(token, materialId, warehouseId, locationId, batchNo);
        return row == null ? BigDecimal.ZERO : new BigDecimal(row.path("availableQuantity").asText());
    }

    private JsonNode findBalanceRow(
            String token,
            long materialId,
            long warehouseId,
            long locationId,
            String batchNo) throws Exception {
        JsonNode inventory = read(mockMvc.perform(get("/api/erp/warehouse/balances")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        for (JsonNode row : records(inventory)) {
            if (row.path("materialId").asLong() == materialId
                    && row.path("warehouseId").asLong() == warehouseId
                    && row.path("locationId").asLong() == locationId
                    && batchNo.equals(row.path("batchNo").asText())) {
                return row;
            }
        }
        return null;
    }

    private JsonNode findBalance(
            JsonNode balances,
            long materialId,
            long warehouseId,
            Long locationId) {
        for (JsonNode row : records(balances)) {
            if (row.path("materialId").asLong() == materialId
                    && row.path("warehouseId").asLong() == warehouseId
                    && (locationId == null || row.path("locationId").asLong() == locationId)) {
                return row;
            }
        }
        throw new AssertionError("未找到库存余额");
    }

    private JsonNode records(JsonNode value) {
        return value.isArray() ? value : value.path("items");
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}

