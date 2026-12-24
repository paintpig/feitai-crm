package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.feitai.crm.model.inventory.InventoryLogView;
import com.feitai.crm.model.inventory.InventoryStockRow;
import com.feitai.crm.model.inventory.InventoryStockView;
import com.feitai.crm.model.inventory.InventorySummary;
import com.feitai.crm.model.inventory.InventoryUnitTotal;
import com.feitai.crm.model.inventory.MaterialStockView;
import org.apache.ibatis.annotations.Param;

public interface InventoryMapper {

    List<InventoryStockView> stocks(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    long countStocks(@Param("keyword") String keyword);

    List<InventoryLogView> logs(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    long countLogs(@Param("keyword") String keyword);

    InventorySummary summary();

    List<InventoryUnitTotal> unitTotals();

    List<InventoryStockRow> exactStockForUpdate(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo);

    int insertStock(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("qualityStatus") String qualityStatus,
            @Param("qualityReferenceType") String qualityReferenceType,
            @Param("qualityReferenceId") Long qualityReferenceId);

    int updateStock(
            @Param("id") Long id,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("oldQuantity") BigDecimal oldQuantity,
            @Param("qualityStatus") String qualityStatus,
            @Param("qualityReferenceType") String qualityReferenceType,
            @Param("qualityReferenceId") Long qualityReferenceId);

    int insertStockLog(
            @Param("bizType") String bizType,
            @Param("bizNo") String bizNo,
            @Param("bizId") Long bizId,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantityChange") BigDecimal quantityChange,
            @Param("balanceAfter") BigDecimal balanceAfter,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark,
            @Param("userId") Long userId);

    List<InventoryStockRow> fifoStockForUpdate(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId);

    List<MaterialStockView> materialStock(@Param("materialId") Long materialId);

    InventoryStockRow stockByIdForUpdate(@Param("id") Long id);

    int updateQualityStatus(
            @Param("id") Long id,
            @Param("qualityStatus") String qualityStatus,
            @Param("qualityReferenceType") String qualityReferenceType,
            @Param("qualityReferenceId") Long qualityReferenceId);
}
