package com.feitai.crm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeitaiCrmApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permissionResourcesAreGroupedByModules() throws Exception {
        String adminToken = login("admin", "Admin@123456");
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
        String adminToken = login("admin", "Admin@123456");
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
        Map<String, Object> employeeBody = map(
                "employeeNo", "QA" + suffix,
                "fullName", "测试员工" + suffix,
                "gender", "U",
                "hireDate", "2026-12-05",
                "employmentStatus", "ACTIVE",
                "orgId", orgId,
                "positionId", positionId,
                "accountStatus", 1,
                "username", username,
                "initialPassword", "User@123456");
        JsonNode employee = read(mockMvc.perform(post("/api/employees")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(employeeBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn());
        long userId = employee.get("userId").asLong();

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

        String userToken = login(username, "User@123456");
        mockMvc.perform(get("/api/employees").header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username == '" + username + "')]").exists());

        mockMvc.perform(get("/api/roles").header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/erp/master").header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void completeErpBusinessFlow() throws Exception {
        String adminToken = login("admin", "Admin@123456");
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        mockMvc.perform(get("/api/erp/master/materials")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());

        long rawMaterialId = findIdByField(master.get("materials"), "materialCode", "FT-RM-001");
        long productId = findIdByField(master.get("materials"), "materialCode", "FT-FG-001");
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

        Map<String, Object> finishBody = map(
                "goodQuantity", 10,
                "actionDate", "2026-12-11",
                "warehouseId", warehouseId,
                "batchNo", "MO-TEST");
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
                .andExpect(jsonPath("$[0].bizType").exists());
        mockMvc.perform(get("/api/erp/production/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workOrders").isArray());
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
        for (JsonNode item : list) {
            if (value.equals(item.path(field).asText())) {
                return item;
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private JsonNode findNodeById(JsonNode list, String field, long value) {
        for (JsonNode item : list) {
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
        for (JsonNode row : inventory) {
            if (row.path("materialId").asLong() == materialId
                    && row.path("warehouseId").asLong() == warehouseId) {
                total = total.add(new BigDecimal(row.path("quantity").asText()));
            }
        }
        return total;
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}

