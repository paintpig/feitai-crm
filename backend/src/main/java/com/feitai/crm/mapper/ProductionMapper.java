package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.model.production.BomSnapshotSource;
import com.feitai.crm.model.production.ProductionMaterial;
import com.feitai.crm.model.production.ProductionOutstandingMaterial;
import com.feitai.crm.model.production.ProductionReport;
import com.feitai.crm.model.production.ProductionSummary;
import com.feitai.crm.model.production.ProductionWorkOrderLock;
import com.feitai.crm.model.production.WorkOrderView;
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

    Integer activeBomMatchCount(
            @Param("bomId") Long bomId,
            @Param("productId") Long productId);

    int insertWorkOrder(
            @Param("workOrderNo") String workOrderNo,
            @Param("productId") Long productId,
            @Param("bomId") Long bomId,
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

    int addIssuedQuantity(
            @Param("snapshotId") Long snapshotId,
            @Param("quantity") BigDecimal quantity);

    int markInProgress(@Param("id") Long id);

    BigDecimal reportedGoodQuantity(@Param("workOrderId") Long workOrderId);

    int insertReport(
            @Param("workOrderId") Long workOrderId,
            @Param("processName") String processName,
            @Param("reportDate") Date reportDate,
            @Param("goodQuantity") BigDecimal goodQuantity,
            @Param("defectQuantity") BigDecimal defectQuantity,
            @Param("operatorEmployeeId") Long operatorEmployeeId,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    BigDecimal materialStandardCost(@Param("materialId") Long materialId);

    int insertFinish(
            @Param("finishNo") String finishNo,
            @Param("workOrderId") Long workOrderId,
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
}
