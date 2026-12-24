package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ProductionDtos;
import com.feitai.crm.mapper.ProductionMapper;
import com.feitai.crm.model.inventory.InventoryStockAllocation;
import com.feitai.crm.model.production.ProductionOutstandingMaterial;
import com.feitai.crm.model.production.ProductionWorkOrderLock;
import com.feitai.crm.model.production.WorkOrderDetail;
import com.feitai.crm.model.production.WorkOrderRouteStep;
import com.feitai.crm.model.production.WorkOrderView;
import com.feitai.crm.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ProductionTraceabilityServiceTest {

    private ProductionMapper mapper;
    private InventoryService inventoryService;
    private ErpMasterService masterService;
    private ProductionService service;

    @BeforeEach
    void setUp() {
        mapper = mock(ProductionMapper.class);
        inventoryService = mock(InventoryService.class);
        masterService = mock(ErpMasterService.class);
        service = new ProductionService(mapper, inventoryService, masterService);
    }

    @Test
    void legacyWorkOrderStillGetsGeneratedProductionBatch() {
        when(mapper.activeProductCount(1L)).thenReturn(1);
        when(mapper.activeBomMatchCount(2L, 1L)).thenReturn(1);
        when(mapper.activeWarehouseCount(3L)).thenReturn(1);
        when(mapper.activeRouteForProduct(null, 1L)).thenReturn(null);
        when(mapper.productionBatchCount(anyString())).thenReturn(0);
        when(mapper.findWorkOrderIdByNo(anyString())).thenReturn(10L);
        when(mapper.bomSnapshotSource(2L)).thenReturn(Collections.emptyList());
        when(mapper.workOrder(10L)).thenReturn(workOrder(10L));
        when(mapper.materials(10L)).thenReturn(Collections.emptyList());
        when(mapper.reports(10L)).thenReturn(Collections.emptyList());
        when(mapper.workOrderRouteSteps(10L)).thenReturn(Collections.emptyList());
        when(mapper.issueLots(10L)).thenReturn(Collections.emptyList());

        ProductionDtos.WorkOrderRequest request = new ProductionDtos.WorkOrderRequest();
        request.productId = 1L;
        request.bomId = 2L;
        request.plannedQuantity = new BigDecimal("5");
        request.warehouseId = 3L;

        WorkOrderDetail detail = service.create(request, user());

        ArgumentCaptor<String> batchNo = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertWorkOrder(
                anyString(),
                batchNo.capture(),
                isNull(),
                isNull(),
                eq(1L),
                eq(2L),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(new BigDecimal("5")),
                isNull(),
                isNull(),
                eq("NORMAL"),
                eq(3L),
                isNull(),
                eq(7L));
        assertTrue(batchNo.getValue().startsWith("PB"));
        assertEquals(10L, detail.getId());
    }

    @Test
    void issuePersistsEveryActuallyConsumedStockLot() {
        when(mapper.lockedOrder(10L)).thenReturn(order("RELEASED"));
        ProductionOutstandingMaterial material = new ProductionOutstandingMaterial(
                20L,
                30L,
                new BigDecimal("5"),
                new BigDecimal("0.55"));
        when(mapper.outstandingMaterials(10L)).thenReturn(Collections.singletonList(material));
        when(mapper.findIssueIdByNo(anyString())).thenReturn(40L);
        when(mapper.findIssueItemId(40L, 20L)).thenReturn(50L);
        when(inventoryService.consumeStockFifo(
                eq(30L),
                eq(3L),
                eq(new BigDecimal("5")),
                eq(new BigDecimal("0.55")),
                eq("MO_ISSUE"),
                anyString(),
                eq(40L),
                eq(7L),
                anyString())).thenReturn(Arrays.asList(
                        new InventoryStockAllocation(
                                60L, 2L, "RAW-A", new BigDecimal("3"),
                                new BigDecimal("0.52"), new BigDecimal("7")),
                        new InventoryStockAllocation(
                                61L, 4L, "RAW-B", new BigDecimal("2"),
                                new BigDecimal("0.60"), new BigDecimal("8"))));
        stubDetail(10L);

        service.issue(10L, user());

        verify(mapper).insertIssueLot(
                50L, 10L, 30L, 60L, 3L, 2L, "RAW-A",
                new BigDecimal("3"), new BigDecimal("0.52"));
        verify(mapper).insertIssueLot(
                50L, 10L, 30L, 61L, 3L, 4L, "RAW-B",
                new BigDecimal("2"), new BigDecimal("0.60"));
    }

    @Test
    void routeStepCannotReportMoreGoodThanPreviousStep() {
        when(mapper.lockedOrder(10L)).thenReturn(order("IN_PROGRESS"));
        when(mapper.reportedGoodQuantity(10L)).thenReturn(BigDecimal.ZERO);
        when(mapper.workOrderRouteSteps(10L)).thenReturn(Arrays.asList(
                routeStep(1, 101L, "P001", "卷绕"),
                routeStep(2, 102L, "P002", "含浸")));
        when(mapper.reportedStepGoodQuantity(10L, 2)).thenReturn(BigDecimal.ZERO);
        when(mapper.reportedStepGoodQuantity(10L, 1)).thenReturn(new BigDecimal("4"));

        ProductionDtos.ProductionActionRequest request = new ProductionDtos.ProductionActionRequest();
        request.stepNo = 2;
        request.goodQuantity = new BigDecimal("5");
        request.inputQuantity = new BigDecimal("5");

        assertThrows(ApiException.class, () -> service.report(10L, request, user()));
        verify(mapper, never()).insertReport(
                anyLong(), any(), any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void eachRouteStepCanReachTheWorkOrderPlannedQuantity() {
        when(mapper.lockedOrder(10L)).thenReturn(order("IN_PROGRESS"));
        stubDetail(10L);
        when(mapper.workOrderRouteSteps(10L)).thenReturn(Arrays.asList(
                routeStep(1, 101L, "P001", "卷绕"),
                routeStep(2, 102L, "P002", "含浸")));
        when(mapper.reportedStepGoodQuantity(10L, 2)).thenReturn(BigDecimal.ZERO);
        when(mapper.reportedStepGoodQuantity(10L, 1)).thenReturn(new BigDecimal("10"));

        ProductionDtos.ProductionActionRequest request = new ProductionDtos.ProductionActionRequest();
        request.stepNo = 2;
        request.goodQuantity = new BigDecimal("10");
        request.inputQuantity = new BigDecimal("10");

        service.report(10L, request, user());

        verify(mapper).insertReport(
                eq(10L), eq(102L), eq(2), eq("P002"), eq("含浸"),
                any(), eq(new BigDecimal("10")), eq(new BigDecimal("10")),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                eq(7L));
    }

    @Test
    void traceReturnsRawLotsWorkOrderAndFinishedLots() {
        WorkOrderView header = workOrder(10L);
        header.setProductionBatchNo("PB-001");
        when(mapper.traceWorkOrder("PB-001")).thenReturn(header);
        when(mapper.workOrderRouteSteps(10L)).thenReturn(Collections.emptyList());
        when(mapper.reports(10L)).thenReturn(Collections.emptyList());
        when(mapper.issueLots(10L)).thenReturn(Collections.emptyList());
        when(mapper.finishedLots(10L)).thenReturn(Collections.emptyList());

        assertNotNull(service.trace("PB-001").getWorkOrder());
    }

    private void stubDetail(Long id) {
        when(mapper.workOrder(id)).thenReturn(workOrder(id));
        when(mapper.materials(id)).thenReturn(Collections.emptyList());
        when(mapper.reports(id)).thenReturn(Collections.emptyList());
        when(mapper.workOrderRouteSteps(id)).thenReturn(Collections.emptyList());
        when(mapper.issueLots(id)).thenReturn(Collections.emptyList());
    }

    private ProductionWorkOrderLock order(String status) {
        ProductionWorkOrderLock order = new ProductionWorkOrderLock();
        order.setId(10L);
        order.setProductionBatchNo("PB-001");
        order.setProductId(1L);
        order.setPlannedQuantity(new BigDecimal("10"));
        order.setCompletedQuantity(BigDecimal.ZERO);
        order.setWarehouseId(3L);
        order.setWorkshopId(8L);
        order.setStatus(status);
        return order;
    }

    private WorkOrderView workOrder(Long id) {
        WorkOrderView view = new WorkOrderView();
        view.setId(id);
        view.setWorkOrderNo("MO-001");
        view.setStatus("DRAFT");
        return view;
    }

    private WorkOrderRouteStep routeStep(int stepNo, Long routeItemId, String code, String name) {
        WorkOrderRouteStep step = new WorkOrderRouteStep();
        step.setStepNo(stepNo);
        step.setRouteItemId(routeItemId);
        step.setProcessCode(code);
        step.setProcessName(name);
        return step;
    }

    private CurrentUser user() {
        CurrentUser user = new CurrentUser();
        user.userId = 7L;
        user.employeeId = 9L;
        return user;
    }
}
