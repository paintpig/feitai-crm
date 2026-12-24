package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.feitai.crm.dto.ProductionDtos;
import com.feitai.crm.mapper.ErpMasterMapper;
import com.feitai.crm.model.production.ProductionRouteView;
import com.feitai.crm.model.production.ProductionTraceability;
import com.feitai.crm.model.production.WorkOrderDetail;
import com.feitai.crm.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@ActiveProfiles("test")
class ProductionTraceabilityIntegrationTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ProductionService productionService;

    @Autowired
    private ErpMasterMapper masterMapper;

    @Test
    void routeIssueReportFinishAndBothTraceDirectionsRemainLinked() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String rawBatchNo = "RAW-" + suffix;
        String finishedBatchNo = "FG-" + suffix;

        Long rawId = insertMaterial("RAW-" + suffix, "测试阳极箔", "RAW", new BigDecimal("0.50"));
        Long productId = insertMaterial("FG-" + suffix, "测试电容器", "FINISHED", new BigDecimal("3.20"));
        Long warehouseId = insertWarehouse("WH-" + suffix);
        Long bomId = insertBom("BOM-" + suffix, productId);
        jdbc.update(
                "INSERT INTO erp_bom_item (bom_id, material_id, quantity, loss_rate, sort_no) "
                        + "VALUES (?, ?, 1, 0, 1)",
                bomId,
                rawId);
        Long processId = insertProcess("P-" + suffix, "卷绕测试工序");
        Long workshopId = insertWorkshop("WS-" + suffix);
        Long lineId = insertLine("LINE-" + suffix, workshopId);
        Long shiftId = insertShift("SHIFT-" + suffix);
        jdbc.update(
                "INSERT INTO inv_stock "
                        + "(material_id, warehouse_id, location_id, batch_no, quantity, "
                        + "locked_quantity, unit_cost, received_at) "
                        + "VALUES (?, ?, 0, ?, 20, 0, 0.50, CURRENT_TIMESTAMP(3))",
                rawId,
                warehouseId,
                rawBatchNo);

        ProductionDtos.RouteRequest routeRequest = new ProductionDtos.RouteRequest();
        routeRequest.productId = productId;
        routeRequest.routeCode = "ROUTE-" + suffix;
        routeRequest.routeName = "测试工艺路线";
        routeRequest.versionNo = "V1.0";
        routeRequest.effectiveDate = LocalDate.now().toString();
        routeRequest.workshopId = workshopId;
        routeRequest.lineId = lineId;
        ProductionDtos.RouteItemRequest routeItem = new ProductionDtos.RouteItemRequest();
        routeItem.processId = processId;
        routeItem.stepNo = 1;
        routeItem.standardMinutes = BigDecimal.TEN;
        routeRequest.items = Collections.singletonList(routeItem);
        ProductionRouteView route = productionService.createRoute(routeRequest);
        assertNotNull(route.getId());

        ProductionDtos.WorkOrderRequest workOrderRequest = new ProductionDtos.WorkOrderRequest();
        workOrderRequest.productId = productId;
        workOrderRequest.bomId = bomId;
        workOrderRequest.routeId = route.getId();
        workOrderRequest.warehouseId = warehouseId;
        workOrderRequest.workshopId = workshopId;
        workOrderRequest.lineId = lineId;
        workOrderRequest.shiftId = shiftId;
        workOrderRequest.plannedQuantity = new BigDecimal("2");
        workOrderRequest.startDate = LocalDate.now().toString();
        workOrderRequest.dueDate = LocalDate.now().plusDays(1).toString();
        WorkOrderDetail workOrder = productionService.create(workOrderRequest, user());
        assertEquals(1, workOrder.getRouteSteps().size());
        assertFalse(workOrder.getProductionBatchNo().isEmpty());

        productionService.release(workOrder.getId());
        productionService.issue(workOrder.getId(), user());
        WorkOrderDetail issued = productionService.detail(workOrder.getId());
        assertEquals(1, issued.getIssueLots().size());
        assertEquals(rawBatchNo, issued.getIssueLots().get(0).getBatchNo());

        ProductionDtos.ProductionActionRequest reportRequest =
                new ProductionDtos.ProductionActionRequest();
        reportRequest.stepNo = 1;
        reportRequest.inputQuantity = new BigDecimal("2");
        reportRequest.goodQuantity = new BigDecimal("2");
        reportRequest.defectQuantity = BigDecimal.ZERO;
        reportRequest.shiftId = shiftId;
        productionService.report(workOrder.getId(), reportRequest, user());

        ProductionDtos.ProductionActionRequest finishRequest =
                new ProductionDtos.ProductionActionRequest();
        finishRequest.goodQuantity = new BigDecimal("2");
        finishRequest.warehouseId = warehouseId;
        finishRequest.batchNo = finishedBatchNo;
        WorkOrderDetail finished = productionService.finish(workOrder.getId(), finishRequest, user());
        assertEquals("COMPLETED", finished.getStatus());

        ProductionTraceability byProductionBatch =
                productionService.trace(workOrder.getProductionBatchNo());
        assertEquals(rawBatchNo, byProductionBatch.getMaterialLots().get(0).getBatchNo());
        assertEquals(finishedBatchNo, byProductionBatch.getFinishedLots().get(0).getFinishedBatchNo());

        ProductionTraceability byFinishedBatch = productionService.trace(finishedBatchNo);
        assertEquals(workOrder.getId(), byFinishedBatch.getWorkOrder().getId());

        List<ProductionTraceability> byRawBatch =
                productionService.traceByRawMaterialBatch(rawBatchNo);
        assertEquals(1, byRawBatch.size());
        assertEquals(workOrder.getId(), byRawBatch.get(0).getWorkOrder().getId());
    }

    @Test
    void workOrderUsesBatchBomYieldAndOnlyThePrimarySubstitute() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Long primaryId = insertMaterial(
                "PAPER-A-" + suffix, "主选电解纸", "RAW", new BigDecimal("0.50"));
        Long substituteId = insertMaterial(
                "PAPER-B-" + suffix, "替代电解纸", "RAW", new BigDecimal("0.60"));
        Long productId = insertMaterial(
                "FG-" + suffix, "批量配方电容器", "FINISHED", new BigDecimal("3.20"));
        Long warehouseId = insertWarehouse("WH-BOM-" + suffix);
        String bomCode = "BOM-" + suffix;
        jdbc.update(
                "INSERT INTO erp_bom "
                        + "(bom_code, product_id, version_no, status, effective_date, "
                        + "base_output_quantity, deleted) "
                        + "VALUES (?, ?, 'V1.0', 'ACTIVE', ?, 100, 0)",
                bomCode,
                productId,
                Date.valueOf(LocalDate.now()));
        Long bomId = jdbc.queryForObject(
                "SELECT id FROM erp_bom WHERE bom_code = ?",
                Long.class,
                bomCode);
        jdbc.update(
                "INSERT INTO erp_bom_item "
                        + "(bom_id, material_id, item_role, substitute_group, primary_flag, "
                        + "quantity, loss_rate, sort_no) "
                        + "VALUES (?, ?, 'PAPER_1', 'PAPER-1', 1, 2.5, 1.5, 1), "
                        + "(?, ?, 'PAPER_1', 'PAPER-1', 0, 2.5, 1.5, 2)",
                bomId,
                primaryId,
                bomId,
                substituteId);

        ProductionDtos.WorkOrderRequest request = new ProductionDtos.WorkOrderRequest();
        request.productId = productId;
        request.bomId = bomId;
        request.warehouseId = warehouseId;
        request.plannedQuantity = new BigDecimal("100");
        request.startDate = LocalDate.now().toString();
        request.dueDate = LocalDate.now().plusDays(1).toString();

        WorkOrderDetail workOrder = productionService.create(request, user());

        assertEquals(1, workOrder.getMaterials().size());
        assertEquals(primaryId, workOrder.getMaterials().get(0).getMaterialId());
        assertEquals(
                0,
                new BigDecimal("2.5375").compareTo(
                        workOrder.getMaterials().get(0).getRequiredQuantity()));
    }

    private Long insertMaterial(
            String code,
            String name,
            String type,
            BigDecimal standardCost) {
        String categoryCode = "FINISHED".equals(type) ? "99-01-01" : "01-01-01";
        String materialFlag = "FINISHED".equals(type)
                ? "F"
                : code.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        int materialKind = "FINISHED".equals(type)
                ? 2
                : "SEMI_FINISHED".equals(type) ? 3 : 1;
        jdbc.update(
                "INSERT INTO md_material "
                        + "(part_no, part_name, mat_flag, material_kind, cat_code, sub_id, "
                        + "third_code, spec_text, unit_id, safe_stock, parse_json, ext_json, "
                        + "supplier_code, is_bom_use, is_danger, is_valuable, is_valid, "
                        + "is_deleted, remark) "
                        + "SELECT ?, ?, ?, ?, sub.cat_code, sub.sub_id, "
                        + "third.third_code, NULL, unit.id, 0, "
                        + "JSON_OBJECT('mat_flag', ?, 'part_no', ?, 'material_type', ?), "
                        + "JSON_OBJECT('standard_cost', ?, 'material_type', ?, "
                        + "'unit_code', 'PCS'), '', 1, 0, 0, 1, 0, NULL "
                        + "FROM bas_material_thirdcat third "
                        + "JOIN bas_material_subcategory sub ON sub.sub_code = third.sub_code "
                        + "JOIN base_unit unit ON unit.unit_code = 'PCS' "
                        + " AND unit.status = 1 AND unit.is_deleted = 0 "
                        + "WHERE third.third_code = ? AND third.is_deleted = 0",
                code,
                name,
                materialFlag,
                materialKind,
                materialFlag,
                code,
                type,
                standardCost,
                type,
                categoryCode);
        Long materialId = jdbc.queryForObject(
                "SELECT id FROM md_material WHERE part_no = ? AND is_deleted = 0",
                Long.class,
                code);
        masterMapper.syncMaterialCompatibility(materialId);
        return materialId;
    }

    private Long insertWarehouse(String code) {
        jdbc.update(
                "INSERT INTO erp_warehouse "
                        + "(warehouse_code, warehouse_name, status, deleted) "
                        + "VALUES (?, '测试仓库', 1, 0)",
                code);
        return jdbc.queryForObject(
                "SELECT id FROM erp_warehouse WHERE warehouse_code = ?",
                Long.class,
                code);
    }

    private Long insertBom(String code, Long productId) {
        jdbc.update(
                "INSERT INTO erp_bom "
                        + "(bom_code, product_id, version_no, status, effective_date, deleted) "
                        + "VALUES (?, ?, 'V1.0', 'ACTIVE', ?, 0)",
                code,
                productId,
                Date.valueOf(LocalDate.now()));
        return jdbc.queryForObject(
                "SELECT id FROM erp_bom WHERE bom_code = ?",
                Long.class,
                code);
    }

    private Long insertProcess(String code, String name) {
        jdbc.update(
                "INSERT INTO erp_process "
                        + "(process_code, process_name, standard_minutes, status) "
                        + "VALUES (?, ?, 10, 1)",
                code,
                name);
        return jdbc.queryForObject(
                "SELECT id FROM erp_process WHERE process_code = ?",
                Long.class,
                code);
    }

    private Long insertWorkshop(String code) {
        jdbc.update(
                "INSERT INTO erp_workshop "
                        + "(workshop_code, workshop_name, status) VALUES (?, '测试车间', 1)",
                code);
        return jdbc.queryForObject(
                "SELECT id FROM erp_workshop WHERE workshop_code = ?",
                Long.class,
                code);
    }

    private Long insertLine(String code, Long workshopId) {
        jdbc.update(
                "INSERT INTO erp_production_line "
                        + "(line_code, line_name, workshop_id, status) "
                        + "VALUES (?, '测试产线', ?, 1)",
                code,
                workshopId);
        return jdbc.queryForObject(
                "SELECT id FROM erp_production_line WHERE line_code = ?",
                Long.class,
                code);
    }

    private Long insertShift(String code) {
        jdbc.update(
                "INSERT INTO erp_shift "
                        + "(shift_code, shift_name, start_time, end_time, status) "
                        + "VALUES (?, '测试班次', '08:00:00', '20:00:00', 1)",
                code);
        return jdbc.queryForObject(
                "SELECT id FROM erp_shift WHERE shift_code = ?",
                Long.class,
                code);
    }

    private CurrentUser user() {
        CurrentUser user = new CurrentUser();
        user.userId = jdbc.queryForObject(
                "SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0",
                Long.class);
        user.employeeId = null;
        return user;
    }
}
