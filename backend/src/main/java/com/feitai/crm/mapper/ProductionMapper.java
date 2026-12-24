package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;

import com.feitai.crm.model.production.BomSnapshotSource;
import com.feitai.crm.model.production.ProductionFinishedLot;
import com.feitai.crm.model.production.ProductionIssueLot;
import com.feitai.crm.model.production.ProductionMaterial;
import com.feitai.crm.model.production.ProductionOutstandingMaterial;
import com.feitai.crm.model.production.ProductionReference;
import com.feitai.crm.model.production.ProductionReport;
import com.feitai.crm.model.production.ProductionRouteItemView;
import com.feitai.crm.model.production.ProductionRouteView;
import com.feitai.crm.model.production.ProductionSourceOrderReference;
import com.feitai.crm.model.production.ProductionSummary;
import com.feitai.crm.model.production.ProductionWorkOrderLock;
import com.feitai.crm.model.production.RouteSnapshotSource;
import com.feitai.crm.model.production.WorkOrderView;
import com.feitai.crm.model.production.WorkOrderRouteStep;
import org.apache.ibatis.annotations.Param;

public interface ProductionMapper {

    List<WorkOrderView> workOrders(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    long countWorkOrders(@Param("keyword") String keyword);

    ProductionSummary statusSummary();

    WorkOrderView workOrder(@Param("id") Long id);

    List<ProductionMaterial> materials(@Param("workOrderId") Long workOrderId);

    List<ProductionReport> reports(@Param("workOrderId") Long workOrderId);

    List<ProductionRouteView> routes(@Param("productId") Long productId);

    List<ProductionRouteItemView> routeItems(@Param("productId") Long productId);

    List<ProductionReference> processes();

    List<ProductionReference> workshops();

    List<ProductionReference> productionLines();

    List<ProductionReference> shifts();

    List<ProductionReference> equipment();

    List<ProductionSourceOrderReference> sourceOrders(@Param("keyword") String keyword);

    int insertRoute(
            @Param("routeCode") String routeCode,
            @Param("routeName") String routeName,
            @Param("productId") Long productId,
            @Param("versionNo") String versionNo,
            @Param("effectiveDate") Date effectiveDate,
            @Param("expiryDate") Date expiryDate,
            @Param("workshopId") Long workshopId,
            @Param("lineId") Long lineId,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Long findRouteIdByCodeVersion(
            @Param("routeCode") String routeCode,
            @Param("versionNo") String versionNo);

    int insertRouteItem(
            @Param("routeId") Long routeId,
            @Param("processId") Long processId,
            @Param("stepNo") Integer stepNo,
            @Param("standardMinutes") BigDecimal standardMinutes,
            @Param("keyStep") Boolean keyStep,
            @Param("qcStep") Boolean qcStep,
            @Param("equipmentType") String equipmentType,
            @Param("standardParameters") String standardParameters,
            @Param("remark") String remark);

    Integer routeCodeVersionCount(
            @Param("routeCode") String routeCode,
            @Param("versionNo") String versionNo);

    Integer activeProcessCount(@Param("id") Long id);

    ProductionRouteView activeRouteForProduct(
            @Param("routeId") Long routeId,
            @Param("productId") Long productId);

    List<RouteSnapshotSource> routeSnapshotSource(@Param("routeId") Long routeId);

    Integer productionBatchCount(@Param("productionBatchNo") String productionBatchNo);

    Long sourceOrderItemId(
            @Param("sourceOrderId") Long sourceOrderId,
            @Param("productId") Long productId);

    Integer activeWorkshopCount(@Param("id") Long id);

    Integer activeLineCount(
            @Param("id") Long id,
            @Param("workshopId") Long workshopId);

    Integer activeShiftCount(@Param("id") Long id);

    Integer activeEquipmentCount(
            @Param("id") Long id,
            @Param("workshopId") Long workshopId);

    Integer activeBomMatchCount(
            @Param("bomId") Long bomId,
            @Param("productId") Long productId);

    int insertWorkOrder(
            @Param("workOrderNo") String workOrderNo,
            @Param("productionBatchNo") String productionBatchNo,
            @Param("sourceOrderId") Long sourceOrderId,
            @Param("sourceOrderItemId") Long sourceOrderItemId,
            @Param("productId") Long productId,
            @Param("bomId") Long bomId,
            @Param("routeId") Long routeId,
            @Param("routeVersion") String routeVersion,
            @Param("workshopId") Long workshopId,
            @Param("lineId") Long lineId,
            @Param("shiftId") Long shiftId,
            @Param("plannedQuantity") BigDecimal plannedQuantity,
            @Param("startDate") Date startDate,
            @Param("dueDate") Date dueDate,
            @Param("priority") String priority,
            @Param("warehouseId") Long warehouseId,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findWorkOrderIdByNo(@Param("workOrderNo") String workOrderNo);

    List<BomSnapshotSource> bomSnapshotSource(@Param("bomId") Long bomId);

    int insertBomSnapshot(
            @Param("workOrderId") Long workOrderId,
            @Param("materialId") Long materialId,
            @Param("requiredQuantity") BigDecimal requiredQuantity,
            @Param("unitCost") BigDecimal unitCost);

    int insertWorkOrderRoute(
            @Param("workOrderId") Long workOrderId,
            @Param("routeId") Long routeId,
            @Param("routeItemId") Long routeItemId,
            @Param("stepNo") Integer stepNo,
            @Param("processId") Long processId,
            @Param("processCode") String processCode,
            @Param("processName") String processName,
            @Param("standardMinutes") BigDecimal standardMinutes,
            @Param("keyStep") Boolean keyStep,
            @Param("qcStep") Boolean qcStep,
            @Param("equipmentType") String equipmentType,
            @Param("standardParameters") String standardParameters,
            @Param("remark") String remark);

    List<WorkOrderRouteStep> workOrderRouteSteps(@Param("workOrderId") Long workOrderId);

    ProductionWorkOrderLock lockedOrder(@Param("id") Long id);

    int releaseWorkOrder(@Param("id") Long id);

    List<ProductionOutstandingMaterial> outstandingMaterials(
            @Param("workOrderId") Long workOrderId);

    int insertIssue(
            @Param("issueNo") String issueNo,
            @Param("workOrderId") Long workOrderId,
            @Param("warehouseId") Long warehouseId,
            @Param("createdBy") Long createdBy);

    Long findIssueIdByNo(@Param("issueNo") String issueNo);

    int insertIssueItem(
            @Param("issueId") Long issueId,
            @Param("snapshotId") Long snapshotId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity);

    Long findIssueItemId(
            @Param("issueId") Long issueId,
            @Param("snapshotId") Long snapshotId);

    int insertIssueLot(
            @Param("issueItemId") Long issueItemId,
            @Param("workOrderId") Long workOrderId,
            @Param("materialId") Long materialId,
            @Param("stockId") Long stockId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost);

    int addIssuedQuantity(
            @Param("snapshotId") Long snapshotId,
            @Param("quantity") BigDecimal quantity);

    int markInProgress(@Param("id") Long id);

    BigDecimal reportedGoodQuantity(@Param("workOrderId") Long workOrderId);

    BigDecimal reportedStepGoodQuantity(
            @Param("workOrderId") Long workOrderId,
            @Param("stepNo") Integer stepNo);

    int insertReport(
            @Param("workOrderId") Long workOrderId,
            @Param("routeItemId") Long routeItemId,
            @Param("stepNo") Integer stepNo,
            @Param("processCode") String processCode,
            @Param("processName") String processName,
            @Param("reportDate") Date reportDate,
            @Param("inputQuantity") BigDecimal inputQuantity,
            @Param("goodQuantity") BigDecimal goodQuantity,
            @Param("defectQuantity") BigDecimal defectQuantity,
            @Param("reworkQuantity") BigDecimal reworkQuantity,
            @Param("scrapQuantity") BigDecimal scrapQuantity,
            @Param("operatorEmployeeId") Long operatorEmployeeId,
            @Param("equipmentId") Long equipmentId,
            @Param("workstation") String workstation,
            @Param("shiftId") Long shiftId,
            @Param("startedAt") Timestamp startedAt,
            @Param("endedAt") Timestamp endedAt,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    BigDecimal materialStandardCost(@Param("materialId") Long materialId);

    int insertFinish(
            @Param("finishNo") String finishNo,
            @Param("workOrderId") Long workOrderId,
            @Param("productionBatchNo") String productionBatchNo,
            @Param("finishDate") Date finishDate,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("totalCost") BigDecimal totalCost,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findFinishIdByNo(@Param("finishNo") String finishNo);

    int insertFinishItem(
            @Param("finishId") Long finishId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost);

    int updateCompleted(
            @Param("id") Long id,
            @Param("completedQuantity") BigDecimal completedQuantity,
            @Param("status") String status);

    Integer activeProductCount(@Param("id") Long id);

    Integer activeWarehouseCount(@Param("id") Long id);

    List<ProductionIssueLot> issueLots(@Param("workOrderId") Long workOrderId);

    List<ProductionFinishedLot> finishedLots(@Param("workOrderId") Long workOrderId);

    WorkOrderView traceWorkOrder(@Param("batchNo") String batchNo);

    List<WorkOrderView> traceWorkOrdersByRawBatch(@Param("batchNo") String batchNo);
}
