package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.feitai.crm.security.JwtService;
import com.feitai.crm.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.bootstrap.sample-data-enabled=true")
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class QualityManagementTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private InventoryService inventoryService;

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
        long sourceItemId = createPurchaseReceiptSource("POSTED");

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
                map("sourceOptionId", createPurchaseReceiptSource("POSTED"), "sampleQty", 4),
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
                        "sourceOptionId", createFinishedLotSource("FQC-SRC"),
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
    void draftPurchaseReceiptCannotStartIqc() throws Exception {
        long sourceItemId = createPurchaseReceiptSource("DRAFT");
        mockMvc.perform(post("/api/erp/quality/inspections/IQC")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "sourceOptionId", sourceItemId,
                                "sampleQty", 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "来源单据不存在、未过账或不可用于当前检验环节"));
    }

    @Test
    void fqcApprovalReleasesOnlyTheSelectedFinishedBatch() throws Exception {
        Long workOrderId = createProductionSource("COMPLETED", "FQC-MULTI");
        String workOrderNo = jdbc.queryForObject(
                "SELECT work_order_no FROM mo_work_order WHERE id = ?",
                String.class,
                workOrderId);
        String firstBatch = "FQC-A-" + unique();
        String secondBatch = "FQC-B-" + unique();
        long firstFinishId = createFinishedLot(workOrderId, firstBatch);
        createFinishedLot(workOrderId, secondBatch);

        JsonNode inspection = createInspection(
                "FQC",
                map(
                        "sourceOptionId", firstFinishId,
                        "brand", "飞泰",
                        "caseSpec", "450V-220uF",
                        "sampleQty", 8),
                "inspectionNo");
        assertEquals(firstFinishId, inspection.path("sourceItemId").asLong());
        assertEquals(firstBatch, inspection.path("batchNo").asText());
        inspection = judgeAll("FQC", inspection);
        inspection = conclude("FQC", inspection.path("id").asLong());
        assertEquals("已判定", inspection.path("status").asText());
        assertEquals(0, inspection.path("releaseFlag").asInt());
        assertStock(firstBatch, "PENDING", "100");
        assertStock(secondBatch, "PENDING", "100");

        JsonNode released = review("FQC", inspection.path("id").asLong(), "放行");
        assertEquals("已审核", released.path("status").asText());
        assertStock(firstBatch, "AVAILABLE", "0");
        assertStock(secondBatch, "PENDING", "100");
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM qc_fqc_main WHERE work_main_no = ?",
                        Integer.class,
                        workOrderNo));
    }

    @Test
    void oqcCriticalNgCannotBeOverriddenByOrdinaryApproval() throws Exception {
        JsonNode inspection = createInspection(
                "OQC",
                map(
                        "sourceOptionId", createSalesDeliverySource("DRAFT"),
                        "sampleQty", 5),
                "inspectionNo");
        JsonNode items = inspection.path("items");
        inspection = judge(
                "OQC",
                inspection.path("id").asLong(),
                items.get(0).path("id").asLong(),
                map(
                        "defectCode", "D15",
                        "defectQty", 1,
                        "measuredValue", "包装破损"));
        for (int index = 1; index < items.size(); index++) {
            inspection = judge(
                    "OQC",
                    inspection.path("id").asLong(),
                    items.get(index).path("id").asLong(),
                    map("measuredValue", "合格"));
        }
        inspection = conclude("OQC", inspection.path("id").asLong());
        assertEquals("拒放出货", inspection.path("conclusion").asText());

        mockMvc.perform(post(
                                "/api/erp/quality/inspections/OQC/"
                                        + inspection.path("id").asLong() + "/review")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                map("action", "放行"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "OQC 存在关键项 NG，不能通过普通审核改为暂缓或放行"));
    }

    @Test
    void quarantineDispositionSupportsReleaseReworkAndScrap() throws Exception {
        assertDisposition("RELEASE", "AVAILABLE", "5");
        assertDisposition("REWORK", "REWORK", "5");
        assertDisposition("SCRAP", "SCRAP", "0");
    }

    @Test
    void zeroBalanceBatchReusesTheIncomingQualityState() {
        String batchNo = "ZERO-REUSE-" + unique();
        Long materialId = requiredId(
                "SELECT id FROM erp_material "
                        + "WHERE material_code = '1132.0HX100LH06065'");
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        jdbc.update(
                "INSERT INTO inv_stock "
                        + "(material_id, warehouse_id, location_id, batch_no, quantity, "
                        + "locked_quantity, unit_cost, quality_status, quality_reference_type, "
                        + "quality_reference_id, received_at) "
                        + "VALUES (?, ?, 0, ?, 0, 0, 1, 'BLOCKED', 'QC_IQC_QUARANTINE', "
                        + "NULL, CURRENT_TIMESTAMP(3))",
                materialId,
                warehouseId,
                batchNo);

        inventoryService.changeStockExact(
                materialId,
                warehouseId,
                0L,
                batchNo,
                new BigDecimal("5"),
                new BigDecimal("1"),
                "TEST_IN",
                "ZERO-REUSE-" + unique(),
                123L,
                0L,
                "批次归零后重新入库",
                "PENDING",
                "PURCHASE_RECEIPT",
                999L);

        Map<String, Object> stock = jdbc.queryForMap(
                "SELECT quantity, quality_status, quality_reference_type, "
                        + "quality_reference_id FROM inv_stock WHERE batch_no = ?",
                batchNo);
        assertEquals(0, new BigDecimal("5").compareTo(
                new BigDecimal(stock.get("quantity").toString())));
        assertEquals("PENDING", stock.get("quality_status"));
        assertEquals("PURCHASE_RECEIPT", stock.get("quality_reference_type"));
        assertEquals(999L, ((Number) stock.get("quality_reference_id")).longValue());
    }

    @Test
    void versionedPlanJudgesSamplesAndBlocksCriticalNgDeviation() throws Exception {
        String planCode = "IQC-FOIL-" + unique().toUpperCase();
        Map<String, Object> planBody = map(
                "planCode", planCode,
                "planName", "阳极箔专用检验方案",
                "stage", "IQC",
                "materialCode", "1132.0HX100LH06065",
                "supplierCode", "SUP-FT-001",
                "samplePlan", "每批抽 3 片",
                "items", Arrays.asList(map(
                        "itemCode", "IQC-LEAK",
                        "itemName", "漏电流",
                        "standardReq", "不大于 80uA/5cm²",
                        "methodTool", "漏电流测试仪",
                        "valueType", "NUMERIC",
                        "lowerLimit", 0,
                        "upperLimit", 80,
                        "unit", "uA/5cm²",
                        "sampleCount", 3,
                        "judgeLevel", "关键项",
                        "status", 1)));
        JsonNode plan = read(mockMvc.perform(post("/api/erp/quality/plans")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(planBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long planId = plan.path("id").asLong();
        assertEquals("DRAFT", plan.path("status").asText());
        assertEquals(1, plan.path("items").size());

        plan = read(mockMvc.perform(post(
                                "/api/erp/quality/plans/" + planId + "/activate")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals("ACTIVE", plan.path("status").asText());
        assertEquals(1, plan.path("current").asInt());

        JsonNode matched = read(mockMvc.perform(get("/api/erp/quality/plans/match")
                        .header("Authorization", bearer())
                        .param("stage", "IQC")
                        .param("materialCode", "1132.0HX100LH06065")
                        .param("supplierCode", "SUP-FT-001"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(planId, matched.path("id").asLong());

        long sourceItemId = createPurchaseReceiptSource("POSTED");
        JsonNode inspection = createInspection(
                "IQC",
                map(
                        "sourceOptionId", sourceItemId,
                        "planId", planId,
                        "sampleQty", 3),
                "inspectionNo");
        assertEquals(planCode, inspection.path("planCode").asText());
        assertEquals(1, inspection.path("items").size());
        long itemId = inspection.path("items").get(0).path("id").asLong();

        mockMvc.perform(post(
                                "/api/erp/quality/inspections/IQC/"
                                        + inspection.path("id").asLong()
                                        + "/judge/" + itemId)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "measuredValue", 42))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "数值型检验项目需完成 3 个样品后方可判定"));

        inspection = saveSample("IQC", inspection.path("id").asLong(), itemId,
                map("sampleNo", 1, "numericValue", 42));
        assertEquals(1, inspection.path("items").get(0).path("sampleCountSaved").asLong());
        assertTrue(inspection.path("items").get(0).path("judgeResult").isNull());
        inspection = saveSample("IQC", inspection.path("id").asLong(), itemId,
                map("sampleNo", 2, "numericValue", 55));
        inspection = saveSample("IQC", inspection.path("id").asLong(), itemId,
                map("sampleNo", 3, "numericValue", 61));
        JsonNode item = inspection.path("items").get(0);
        assertEquals("OK", item.path("judgeResult").asText());
        assertEquals(3, item.path("samples").size());

        inspection = saveSample("IQC", inspection.path("id").asLong(), itemId,
                map(
                        "sampleNo", 1,
                        "numericValue", 81,
                        "defectCode", "D12",
                        "defectQty", 1));
        item = inspection.path("items").get(0);
        assertEquals("NG", item.path("judgeResult").asText());
        assertEquals("NG", item.path("samples").get(0).path("autoResult").asText());
        assertEquals("不合格", conclude("IQC", inspection.path("id").asLong())
                .path("conclusion").asText());
        mockMvc.perform(post(
                                "/api/erp/quality/inspections/IQC/"
                                        + inspection.path("id").asLong() + "/review")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                map("action", "特采接收"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "关键项 NG 不得普通特采接收，请完成根因分析和技术评审"));

        JsonNode version = read(mockMvc.perform(post(
                                "/api/erp/quality/plans/" + planId + "/versions")
                        .header("Authorization", bearer()))
                .andExpect(status().isCreated())
                .andReturn());
        assertEquals(2, version.path("versionNo").asInt());
        assertEquals("DRAFT", version.path("status").asText());
        assertEquals(1, version.path("items").size());

        planBody.put("planName", "阳极箔专用检验方案（修订）");
        JsonNode updatedVersion = read(mockMvc.perform(put(
                                "/api/erp/quality/plans/" + version.path("id").asLong())
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(planBody)))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(planCode, updatedVersion.path("planCode").asText());
        assertEquals("阳极箔专用检验方案（修订）",
                updatedVersion.path("planName").asText());
        assertEquals(2, updatedVersion.path("versionNo").asInt());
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

    private JsonNode saveSample(
            String stage, long inspectionId, long itemId, Map<String, Object> body)
            throws Exception {
        return read(mockMvc.perform(post(
                                "/api/erp/quality/inspections/" + stage + "/" + inspectionId
                                        + "/items/" + itemId + "/samples")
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
        Long materialId = requiredId(
                "SELECT id FROM erp_material "
                        + "WHERE material_code = '1132.0HX100LH06065'");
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
                "SELECT id FROM erp_material "
                        + "WHERE material_code = 'RHS121M2G18303V1AZCZ30'");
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
                "SELECT id FROM erp_material "
                        + "WHERE material_code = 'RHS121M2G18303V1AZCZ30'");
        Long bomId = requiredId(
                "SELECT id FROM erp_bom WHERE product_id = ? ORDER BY id LIMIT 1", productId);
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        jdbc.update(
                "INSERT INTO mo_work_order "
                        + "(work_order_no, production_batch_no, product_id, bom_id, planned_quantity, "
                        + "completed_quantity, start_date, due_date, status, default_warehouse_id, "
                        + "created_by) VALUES (?, ?, ?, ?, 100, ?, CURRENT_DATE, CURRENT_DATE, ?, ?, 0)",
                prefix + "-" + suffix,
                "PB-" + suffix,
                productId,
                bomId,
                "COMPLETED".equals(status) ? 100 : 30,
                status,
                warehouseId);
        return requiredId(
                "SELECT id FROM mo_work_order WHERE work_order_no = ?", prefix + "-" + suffix);
    }

    private long createFinishedLotSource(String prefix) {
        Long workOrderId = createProductionSource("COMPLETED", prefix);
        return createFinishedLot(workOrderId, "FQC-LOT-" + unique());
    }

    private long createFinishedLot(Long workOrderId, String batchNo) {
        String suffix = unique();
        String workOrderNo = jdbc.queryForObject(
                "SELECT work_order_no FROM mo_work_order WHERE id = ?",
                String.class,
                workOrderId);
        String productionBatchNo = jdbc.queryForObject(
                "SELECT production_batch_no FROM mo_work_order WHERE id = ?",
                String.class,
                workOrderId);
        Long productId = jdbc.queryForObject(
                "SELECT product_id FROM mo_work_order WHERE id = ?",
                Long.class,
                workOrderId);
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        Long locationId = jdbc.queryForObject(
                "SELECT id FROM erp_location WHERE warehouse_id = ? ORDER BY id LIMIT 1",
                Long.class,
                warehouseId);
        long safeLocationId = locationId == null ? 0L : locationId;
        String finishNo = "QC-MF-" + suffix;
        jdbc.update(
                "INSERT INTO mo_finish "
                        + "(finish_no, work_order_id, production_batch_no, finish_date, "
                        + "warehouse_id, location_id, batch_no, total_cost, status, created_by) "
                        + "VALUES (?, ?, ?, CURRENT_DATE, ?, ?, ?, 100, 'POSTED', 0)",
                finishNo,
                workOrderId,
                productionBatchNo,
                warehouseId,
                safeLocationId,
                batchNo);
        Long finishId = requiredId(
                "SELECT id FROM mo_finish WHERE finish_no = ?", finishNo);
        jdbc.update(
                "INSERT INTO mo_finish_item "
                        + "(finish_id, material_id, quantity, unit_cost) VALUES (?, ?, 100, 1)",
                finishId,
                productId);
        jdbc.update(
                "INSERT INTO inv_stock "
                        + "(material_id, warehouse_id, location_id, batch_no, quantity, "
                        + "locked_quantity, unit_cost, quality_status, quality_reference_type, "
                        + "quality_reference_id, received_at) "
                        + "VALUES (?, ?, ?, ?, 100, 100, 1, 'PENDING', 'MO_FINISH', ?, "
                        + "CURRENT_TIMESTAMP(3))",
                productId,
                warehouseId,
                safeLocationId,
                batchNo,
                finishId);
        Long stockId = requiredId(
                "SELECT id FROM inv_stock WHERE batch_no = ?", batchNo);
        jdbc.update(
                "INSERT INTO wh_stock_freeze "
                        + "(freeze_no, stock_id, material_id, warehouse_id, location_id, "
                        + "batch_no, freeze_type, initial_quantity, quantity, status, "
                        + "source_no, source_line_id, created_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'QC_FQC', 100, 100, 'ACTIVE', ?, ?, 0)",
                "QC-QH-FQC-" + suffix,
                stockId,
                productId,
                warehouseId,
                safeLocationId,
                batchNo,
                workOrderNo,
                finishId);
        return finishId;
    }

    private void assertStock(
            String batchNo,
            String expectedStatus,
            String expectedLockedQuantity) {
        Map<String, Object> stock = jdbc.queryForMap(
                "SELECT quality_status, locked_quantity FROM inv_stock "
                        + "WHERE batch_no = ? ORDER BY id LIMIT 1",
                batchNo);
        assertEquals(expectedStatus, stock.get("quality_status"));
        assertEquals(
                0,
                new BigDecimal(expectedLockedQuantity).compareTo(
                        new BigDecimal(stock.get("locked_quantity").toString())));
    }

    private void assertDisposition(
            String action,
            String expectedQualityStatus,
            String expectedQuantity) throws Exception {
        String batchNo = "QUARANTINE-" + action + "-" + unique();
        long freezeId = createQuarantineHold(batchNo);
        mockMvc.perform(post(
                                "/api/erp/warehouse/freezes/" + freezeId
                                        + "/quality-disposition")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "action", action,
                                "remark", "隔离品处置自动化测试"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"))
                .andExpect(jsonPath("$.quantity").value(0));

        Map<String, Object> stock = jdbc.queryForMap(
                "SELECT quantity, locked_quantity, quality_status FROM inv_stock "
                        + "WHERE batch_no = ?",
                batchNo);
        assertEquals(0, new BigDecimal(expectedQuantity).compareTo(
                new BigDecimal(stock.get("quantity").toString())));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                new BigDecimal(stock.get("locked_quantity").toString())));
        assertEquals(expectedQualityStatus, stock.get("quality_status"));
    }

    private long createQuarantineHold(String batchNo) {
        String suffix = unique();
        Long materialId = requiredId(
                "SELECT id FROM erp_material "
                        + "WHERE material_code = '1132.0HX100LH06065'");
        Long warehouseId = requiredId(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = 'WH-FT-001'");
        Long locationId = jdbc.queryForObject(
                "SELECT id FROM erp_location WHERE warehouse_id = ? ORDER BY id LIMIT 1",
                Long.class,
                warehouseId);
        long safeLocationId = locationId == null ? 0L : locationId;
        jdbc.update(
                "INSERT INTO inv_stock "
                        + "(material_id, warehouse_id, location_id, batch_no, quantity, "
                        + "locked_quantity, unit_cost, quality_status, quality_reference_type, "
                        + "received_at) "
                        + "VALUES (?, ?, ?, ?, 5, 5, 1, 'BLOCKED', "
                        + "'QC_IQC_QUARANTINE', CURRENT_TIMESTAMP(3))",
                materialId,
                warehouseId,
                safeLocationId,
                batchNo);
        Long stockId = requiredId(
                "SELECT id FROM inv_stock WHERE batch_no = ?", batchNo);
        jdbc.update(
                "INSERT INTO wh_stock_freeze "
                        + "(freeze_no, stock_id, material_id, warehouse_id, location_id, "
                        + "batch_no, freeze_type, initial_quantity, quantity, status, "
                        + "source_no, created_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'QC_IQC_QUARANTINE', 5, 5, "
                        + "'ACTIVE', ?, 0)",
                "QC-QIQ-" + suffix,
                stockId,
                materialId,
                warehouseId,
                safeLocationId,
                batchNo,
                "QC-RCV-" + suffix);
        long freezeId = requiredId(
                "SELECT id FROM wh_stock_freeze WHERE freeze_no = ?", "QC-QIQ-" + suffix);
        jdbc.update(
                "UPDATE inv_stock SET quality_reference_id = ? WHERE id = ?",
                freezeId,
                stockId);
        return freezeId;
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
