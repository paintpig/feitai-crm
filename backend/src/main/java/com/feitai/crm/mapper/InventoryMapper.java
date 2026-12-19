package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface InventoryMapper {

    List<Map<String, Object>> stocks();

    List<Map<String, Object>> logs();

    List<Map<String, Object>> exactStockForUpdate(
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
            @Param("unitCost") BigDecimal unitCost);

    int updateStock(
            @Param("id") Long id,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("oldQuantity") BigDecimal oldQuantity);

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

    List<Map<String, Object>> fifoStockForUpdate(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId);

    List<Map<String, Object>> materialStock(@Param("materialId") Long materialId);
}
