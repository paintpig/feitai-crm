package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.feitai.crm.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.bootstrap.sample-data-enabled=true")
@AutoConfigureMockMvc
@Transactional
class QualityManagementTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtService jwtService;

    private String adminToken;

    @BeforeEach
    void authenticateWithoutDependingOnTheLocalAdminPassword() {
        jdbc.update(
                "UPDATE sys_user SET must_change_password = 0, failed_login_count = 0, "
                        + "locked_until = NULL WHERE username = 'admin'");
        Long userId = jdbc.queryForObject(
                "SELECT id FROM sys_user WHERE username = 'admin'", Long.class);
        Integer tokenVersion = jdbc.queryForObject(
                "SELECT token_version FROM sys_user WHERE id = ?", Integer.class, userId);
        adminToken = jwtService.issue(userId, "admin", tokenVersion);
    }

    @Test
    void iqcNgFlowCreatesALedgerEntryAndClosesAfterIsolation() throws Exception {
        long sourceItemId = createPurchaseReceiptSource("DRAFT");

        JsonNode references = read(mockMvc.perform(get("/api/erp/quality/references")
                        .header("Authorization", bearer())
                        .param("stage", "IQC"))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(references.path("sources").isArray());
        assertTrue(hasId(references.path("sources"), sourceItemId));

        JsonNode inspection = createInspection(
                "IQC",
                map("sourceOptionId", sourceItemId, "sampleQty", 8),
                "inspectionNo");
        long inspectionId = inspection.path("id").asLong();
        assertEquals(8, inspection.path("items").size());
        assertEquals("待检", inspection.path("status").asText());

        mockMvc.perform(post("/api/erp/quality/inspections/IQC/" + inspectionId + "/conclude")
                        .header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("仍有检验项目未判定，不能生成批次结论"));

        JsonNode items = inspection.path("items");
        mockMvc.perform(post(
                                "/api/erp/quality/inspections/IQC/" + inspectionId
                                        + "/judge/" + items.get(0).path("id").asLong())
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "defectCode", "D15",
                                "defectQty", new BigDecimal("1")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("缺陷代码不适用于当前检验环节"));

        JsonNode firstItem = items.get(0);
        inspection = judge(
                "IQC",
                inspectionId,
                firstItem.path("id").asLong(),
                map(
                        "defectCode", "D12",
                        "defectQty", new BigDecimal("1"),
                        "dutyType", 1,
                        "dutyName", "供应商"));
        JsonNode temporaryRecord = read(mockMvc.perform(get(
                                "/api/erp/quality/defect-records")
                        .header("Authorization", bearer())
                        .param("stage", "IQC"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1, temporaryRecord.path("total").asLong());

        inspection = judge(
                "IQC",
                inspectionId,
                firstItem.path("id").asLong(),
                map("measuredValue", "复检合格"));
        JsonNode clearedRecord = read(mockMvc.perform(get(
                                "/api/erp/quality/defect-records")
                        .header("Authorization", bearer())
                        .param("stage", "IQC"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(0, clearedRecord.path("total").asLong());

        inspection = judge(
                "IQC",
                inspectionId,
                firstItem.path("id").asLong(),
                map(
                        "measuredValue", "不合格",
                        "defectCode", "D12",
                        "defectQty", new BigDecimal("1"),
                        "dutyType", 1,
                        "dutyName", "供应商",
                        "disposal", "退回"));
        for (int index = 0; index < items.size(); index++) {
            JsonNode item = items.get(index);
            if (index == 0) {
                continue;
            }
            Map<String, Object> body = map("measuredValue", "合格");
            inspection = judge("IQC", inspectionId, item.path("id").asLong(), body);
        }
        assertEquals(8, inspection.path("judgedCount").asLong());

        inspection = conclude("IQC", inspectionId);
        assertEquals("不合格", inspection.path("conclusion").asText());
        assertEquals("已判定", inspection.path("status").asText());

        inspection = review("IQC", inspectionId, "隔离");
        assertEquals("已关闭", inspection.path("status").asText());
        assertEquals(0, inspection.path("releaseFlag").asInt());

        JsonNode records = read(mockMvc.perform(get("/api/erp/quality/defect-records")
                        .header("Authorization", bearer())
                        .param("stage", "IQC")
                        .param("keyword", "D12")
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1, records.path("total").asLong());
        JsonNode defect = records.path("items").get(0);
        assertEquals("开放", defect.path("recordStatus").asText());
        assertEquals("D12", defect.path("defectCode").asText());
        assertEquals("供应商", defect.path("dutyName").asText());
        assertEquals("qc_iqc_item", defect.path("itemSource").asText());
    }

    @Test
    void allFourInspectionStagesShareTheSameStandardsAndConclusionModel() throws Exception {
        JsonNode iqc = createInspection(
                "IQC",
                map("sourceOptionId", createPurchaseReceiptSource("DRAFT"), "sampleQty", 4),
                "inspectionNo");
        assertEquals(8, judgeAll("IQC", iqc).path("judgedCount").asLong());
        assertEquals("合格", conclude("IQC", iqc.path("id").asLong())
                .path("conclusion").asText());

        JsonNode ipqc = createInspection(
                "IPQC",
                map(
                        "sourceOptionId", createProductionSource("IN_PROGRESS", "IPQC-SRC"),
                        "process", "卷绕/装配",
                        "shift", "白班",
                        "machineNo", "DJ-01",
                        "sampleQty", 3),
                "inspectionNo");
        assertEquals(3, ipqc.path("items").size());
        assertEquals(3, judgeAll("IPQC", ipqc).path("judgedCount").asLong());
        assertEquals("合格", conclude("IPQC", ipqc.path("id").asLong())
                .path("conclusion").asText());

        JsonNode fqc = createInspection(
                "FQC",
                map(
                        "sourceOptionId", createProductionSource("COMPLETED", "FQC-SRC"),
                        "brand", "飞泰",
                        "caseSpec", "450V-220uF",
                        "sampleQty", 8),
                "inspectionNo");
        assertEquals(100, fqc.path("batchQty").asInt());
        assertEquals(8, fqc.path("items").size());
        assertEquals(8, judgeAll("FQC", fqc).path("judgedCount").asLong());
        assertEquals("合格", conclude("FQC", fqc.path("id").asLong())
                .path("conclusion").asText());

        JsonNode oqc = createInspection(
                "OQC",
                map("sourceOptionId", createSalesDeliverySource("DRAFT"), "sampleQty", 5),
                "inspectionNo");
        assertEquals(5, oqc.path("items").size());
        assertEquals(5, judgeAll("OQC", oqc).path("judgedCount").asLong());
        assertEquals("放行", conclude("OQC", oqc.path("id").asLong())
                .path("conclusion").asText());
        JsonNode released = review("OQC", oqc.path("id").asLong(), "放行");
        assertEquals("已审核", released.path("status").asText());
        assertEquals("放行", released.path("conclusion").asText());
    }

    @Test
    void inspectionAndLedgerListsUseTheSharedPaginationEnvelope() throws Exception {
        JsonNode inspections = read(mockMvc.perform(get("/api/erp/quality/inspections")
                        .header("Authorization", bearer())
                        .param("page", "2")
                        .param("pageSize", "5"))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(inspections.path("items").isArray());
        assertEquals(2, inspections.path("page").asInt());
        assertEquals(5, inspections.path("pageSize").asInt());
        assertTrue(inspections.path("total").asLong() >= inspections.path("items").size());

        JsonNode records = read(mockMvc.perform(get("/api/erp/quality/defect-records")
                        .header("Authorization", bearer())
                        .param("page", "1")
                        .param("pageSize", "3"))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(records.path("items").isArray());
        assertEquals(1, records.path("page").asInt());
        assertEquals(3, records.path("pageSize").asInt());
        assertFalse(records.path("items").isMissingNode());
    }

    @Test
    @WithMockUser(authorities = "inventory:view")
    void qualityViewPermissionIsRequired() throws Exception {
        mockMvc.perform(get("/api/erp/quality/summary"))
                .andExpect(status().isForbidden());
    }

    private JsonNode createInspection(
            String stage, Map<String, Object> body, String ignoredField) throws Exception {
        return read(mockMvc.perform(post("/api/erp/quality/inspections/" + stage)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private JsonNode judgeAll(String stage, JsonNode inspection) throws Exception {
        long inspectionId = inspection.path("id").asLong();
        JsonNode current = inspection;
        for (JsonNode item : inspection.path("items")) {
            current = judge(
                    stage,
                    inspectionId,
                    item.path("id").asLong(),
                    map("measuredValue", "合格"));
        }
        return current;
    }

    private JsonNode judge(
            String stage, long inspectionId, long itemId, Map<String, Object> body)
            throws Exception {
        return read(mockMvc.perform(post(
                                "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                        + "/judge/" + itemId)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isOk())
                .andReturn());
    }

    private JsonNode conclude(String stage, long inspectionId) throws Exception {
        return read(mockMvc.perform(post(
                                "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                        + "/conclude")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn());
    }

    private JsonNode review(String stage, long inspectionId, String action) throws Exception {
        return read(mockMvc.perform(post(
                                "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                        + "/review")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map("action", action))))
                .andExpect(status().isOk())
                .andReturn());
    }

    private long createPurchaseReceiptSource(String status) {
        String suffix = unique();
        Long materialId = requiredId("SELECT id FROM erp_material WHERE material_code = 'FT-RM-001'");
        Long supplierId = requiredId(
                "SELECT id FROM erp_supplier WHERE supplier_code = 'SUP-FT-001'");
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        Long locationId = jdbc.queryForObject(
                "SELECT id FROM erp_location WHERE warehouse_id = ? ORDER BY id LIMIT 1",
                Long.class,
                warehouseId);

        jdbc.update(
                "INSERT INTO pur_order "
                        + "(order_no, supplier_id, order_date, status, total_amount, created_by) "
                        + "VALUES (?, ?, CURRENT_DATE, 'APPROVED', 0, 0)",
                "QC-PO-" + suffix,
                supplierId);
        Long orderId = requiredId(
                "SELECT id FROM pur_order WHERE order_no = ?", "QC-PO-" + suffix);
        jdbc.update(
                "INSERT INTO pur_order_item "
                        + "(order_id, material_id, quantity, received_quantity, unit_price, amount) "
                        + "VALUES (?, ?, 100, 0, 1, 100)",
                orderId,
                materialId);
        Long orderItemId = requiredId(
                "SELECT id FROM pur_order_item WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                orderId);
        jdbc.update(
                "INSERT INTO pur_receipt "
                        + "(receipt_no, order_id, supplier_id, receipt_date, warehouse_id, status, "
                        + "created_by) VALUES (?, ?, ?, CURRENT_DATE, ?, ?, 0)",
                "QC-RCV-" + suffix,
                orderId,
                supplierId,
                warehouseId,
                status);
        Long receiptId = requiredId(
                "SELECT id FROM pur_receipt WHERE receipt_no = ?", "QC-RCV-" + suffix);
        jdbc.update(
                "INSERT INTO pur_receipt_item "
                        + "(receipt_id, order_item_id, material_id, quantity, unit_price, "
                        + "batch_no, location_id) VALUES (?, ?, ?, 100, 1, ?, ?)",
                receiptId,
                orderItemId,
                materialId,
                "LOT-" + suffix,
                locationId == null ? 0 : locationId);
        return requiredId(
                "SELECT id FROM pur_receipt_item WHERE receipt_id = ? ORDER BY id DESC LIMIT 1",
                receiptId);
    }

    private long createSalesDeliverySource(String status) {
        String suffix = unique();
        Long materialId = requiredId(
                "SELECT id FROM erp_material WHERE material_code = 'FT-FG-001'");
        Long customerId = requiredId(
                "SELECT id FROM erp_customer WHERE customer_code = 'CUS-FT-001'");
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        Long locationId = jdbc.queryForObject(
                "SELECT id FROM erp_location WHERE warehouse_id = ? ORDER BY id LIMIT 1",
                Long.class,
                warehouseId);

        jdbc.update(
                "INSERT INTO sal_order "
                        + "(order_no, customer_id, order_date, status, total_amount, created_by) "
                        + "VALUES (?, ?, CURRENT_DATE, 'APPROVED', 0, 0)",
                "QC-SO-" + suffix,
                customerId);
        Long orderId = requiredId(
                "SELECT id FROM sal_order WHERE order_no = ?", "QC-SO-" + suffix);
        jdbc.update(
                "INSERT INTO sal_order_item "
                        + "(order_id, material_id, quantity, delivered_quantity, unit_price, amount) "
                        + "VALUES (?, ?, 50, 0, 1, 50)",
                orderId,
                materialId);
        Long orderItemId = requiredId(
                "SELECT id FROM sal_order_item WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                orderId);
        jdbc.update(
                "INSERT INTO sal_delivery "
                        + "(delivery_no, order_id, customer_id, delivery_date, warehouse_id, status, "
                        + "created_by) VALUES (?, ?, ?, CURRENT_DATE, ?, ?, 0)",
                "QC-DEL-" + suffix,
                orderId,
                customerId,
                warehouseId,
                status);
        Long deliveryId = requiredId(
                "SELECT id FROM sal_delivery WHERE delivery_no = ?", "QC-DEL-" + suffix);
        jdbc.update(
                "INSERT INTO sal_delivery_item "
                        + "(delivery_id, order_item_id, material_id, quantity, unit_price, "
                        + "location_id, batch_no) VALUES (?, ?, ?, 50, 1, ?, ?)",
                deliveryId,
                orderItemId,
                materialId,
                locationId == null ? 0 : locationId,
                "FG-LOT-" + suffix);
        return requiredId(
                "SELECT id FROM sal_delivery_item WHERE delivery_id = ? ORDER BY id DESC LIMIT 1",
                deliveryId);
    }

    private long createProductionSource(String status, String prefix) {
        String suffix = unique();
        Long productId = requiredId(
                "SELECT id FROM erp_material WHERE material_code = 'FT-FG-001'");
        Long bomId = requiredId(
                "SELECT id FROM erp_bom WHERE product_id = ? ORDER BY id LIMIT 1", productId);
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        jdbc.update(
                "INSERT INTO mo_work_order "
                        + "(work_order_no, product_id, bom_id, planned_quantity, "
                        + "completed_quantity, start_date, due_date, status, default_warehouse_id, "
                        + "created_by) VALUES (?, ?, ?, 100, ?, CURRENT_DATE, CURRENT_DATE, ?, ?, 0)",
                prefix + "-" + suffix,
                productId,
                bomId,
                "COMPLETED".equals(status) ? 100 : 30,
                status,
                warehouseId);
        return requiredId(
                "SELECT id FROM mo_work_order WHERE work_order_no = ?", prefix + "-" + suffix);
    }

    private Long requiredId(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private String bearer() {
        return "Bearer " + adminToken;
    }

    private boolean hasId(JsonNode nodes, long expectedId) {
        for (JsonNode node : nodes) {
            if (node.path("id").asLong() == expectedId) {
                return true;
            }
        }
        return false;
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}
