package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.mapper.InventoryMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryMapper mapper;

    public InventoryService(InventoryMapper mapper) {
        this.mapper = mapper;
    }

    public List<Map<String, Object>> list() {
        return mapper.stocks();
    }

    public List<Map<String, Object>> logs() {
        return mapper.logs();
    }

    @Transactional
    public BigDecimal changeStock(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            BigDecimal delta,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        BigDecimal safeDelta = ErpSupport.decimal(delta);
        Long safeLocationId = locationId == null ? 0L : locationId;
        String safeBatchNo = ErpSupport.text(batchNo);
        if (safeDelta.compareTo(BigDecimal.ZERO) < 0
                && safeLocationId == 0L
                && safeBatchNo.isEmpty()) {
            return consumeFifo(
                    materialId,
                    warehouseId,
                    safeDelta.negate(),
                    unitCost,
                    bizType,
                    bizNo,
                    bizId,
                    userId,
                    remark);
        }
        return changeStockExact(
                materialId,
                warehouseId,
                safeLocationId,
                safeBatchNo,
                safeDelta,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark);
    }

    @Transactional
    public BigDecimal changeStockExact(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            BigDecimal delta,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        Long safeLocationId = locationId == null ? 0L : locationId;
        String safeBatchNo = ErpSupport.text(batchNo);
        BigDecimal safeDelta = ErpSupport.decimal(delta);
        if (safeDelta.compareTo(BigDecimal.ZERO) == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库存变动数量不能为 0");
        }

        List<StockRow> rows = stockRows(mapper.exactStockForUpdate(
                materialId, warehouseId, safeLocationId, safeBatchNo));

        BigDecimal oldQuantity = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).quantity;
        BigDecimal newQuantity = oldQuantity.add(safeDelta);
        if (newQuantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "库存不足：物料 ID " + materialId + " 当前余额 "
                            + oldQuantity.stripTrailingZeros().toPlainString());
        }

        BigDecimal oldCost = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).unitCost;
        BigDecimal newCost = oldCost;
        BigDecimal incomingCost = ErpSupport.decimal(unitCost);
        if (safeDelta.compareTo(BigDecimal.ZERO) > 0 && incomingCost.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal oldValue = oldQuantity.max(BigDecimal.ZERO).multiply(oldCost);
            BigDecimal incomingValue = safeDelta.multiply(incomingCost);
            newCost = oldValue.add(incomingValue).divide(newQuantity, 4, RoundingMode.HALF_UP);
        }

        if (rows.isEmpty()) {
            mapper.insertStock(
                    materialId,
                    warehouseId,
                    safeLocationId,
                    safeBatchNo,
                    newQuantity,
                    newCost);
        } else {
            StockRow row = rows.get(0);
            if (newQuantity.compareTo(row.lockedQuantity) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "可用库存不足，存在已锁定库存");
            }
            mapper.updateStock(row.id, newQuantity, newCost, oldQuantity);
        }

        mapper.insertStockLog(
                bizType,
                bizNo,
                bizId,
                materialId,
                warehouseId,
                safeLocationId,
                safeBatchNo,
                safeDelta,
                newQuantity,
                safeDelta.compareTo(BigDecimal.ZERO) > 0 && incomingCost.compareTo(BigDecimal.ZERO) > 0
                        ? incomingCost
                        : oldCost,
                remark,
                userId == null ? 0L : userId);
        return newQuantity;
    }

    @Transactional
    public BigDecimal decreaseStockFifo(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            BigDecimal quantity,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        return consumeFifo(
                materialId,
                warehouseId,
                quantity,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark);
    }

    private BigDecimal consumeFifo(
            Long materialId,
            Long warehouseId,
            BigDecimal requestedQuantity,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        BigDecimal remaining = ErpSupport.decimal(requestedQuantity);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "出库数量必须大于 0");
        }

        List<StockRow> rows = stockRows(mapper.fifoStockForUpdate(materialId, warehouseId));

        BigDecimal available = rows.stream()
                .map(row -> row.quantity.subtract(row.lockedQuantity))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (available.compareTo(remaining) < 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "可用库存不足（FIFO）：需求 "
                            + remaining.stripTrailingZeros().toPlainString()
                            + "，可用 "
                            + available.stripTrailingZeros().toPlainString());
        }

        BigDecimal lastBalance = BigDecimal.ZERO;
        for (StockRow row : rows) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal availableInRow = row.quantity.subtract(row.lockedQuantity);
            if (availableInRow.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal allocated = availableInRow.min(remaining);
            lastBalance = changeStockExact(
                    materialId,
                    warehouseId,
                    row.locationId,
                    row.batchNo,
                    allocated.negate(),
                    unitCost == null ? row.unitCost : unitCost,
                    bizType,
                    bizNo,
                    bizId,
                    userId,
                    remark);
            remaining = remaining.subtract(allocated);
        }
        return lastBalance;
    }

    public List<Map<String, Object>> materialStock(Long materialId) {
        if (materialId == null) {
            return Collections.emptyList();
        }
        return mapper.materialStock(materialId);
    }

    private List<StockRow> stockRows(List<Map<String, Object>> rows) {
        return rows.stream().map(this::stockRow).collect(java.util.stream.Collectors.toList());
    }

    private StockRow stockRow(Map<String, Object> row) {
        return new StockRow(
                ((Number) row.get("id")).longValue(),
                (BigDecimal) row.get("quantity"),
                (BigDecimal) row.get("lockedQuantity"),
                (BigDecimal) row.get("unitCost"),
                ((Number) row.get("locationId")).longValue(),
                row.get("batchNo") == null ? "" : String.valueOf(row.get("batchNo")));
    }

    private static class StockRow {
        private final long id;
        private final BigDecimal quantity;
        private final BigDecimal lockedQuantity;
        private final BigDecimal unitCost;
        private final long locationId;
        private final String batchNo;

        private StockRow(
                long id,
                BigDecimal quantity,
                BigDecimal lockedQuantity,
                BigDecimal unitCost,
                long locationId,
                String batchNo) {
            this.id = id;
            this.quantity = quantity;
            this.lockedQuantity = lockedQuantity;
            this.unitCost = unitCost;
            this.locationId = locationId;
            this.batchNo = batchNo == null ? "" : batchNo;
        }
    }
}
