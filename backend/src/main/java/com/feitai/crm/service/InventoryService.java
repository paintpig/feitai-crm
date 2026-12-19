package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.mapper.InventoryMapper;
import com.feitai.crm.model.inventory.InventoryLogView;
import com.feitai.crm.model.inventory.InventoryStockRow;
import com.feitai.crm.model.inventory.InventoryStockView;
import com.feitai.crm.model.inventory.InventorySummary;
import com.feitai.crm.model.inventory.MaterialStockView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryMapper mapper;

    public InventoryService(InventoryMapper mapper) {
        this.mapper = mapper;
    }

    public PageResult<InventoryStockView> list(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        long total = mapper.countStocks(search);
        return new PageResult<>(
                mapper.stocks(search, PageParams.offset(page, pageSize), pageSize),
                total,
                page,
                pageSize);
    }

    public PageResult<InventoryLogView> logs(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        long total = mapper.countLogs(search);
        return new PageResult<>(
                mapper.logs(search, PageParams.offset(page, pageSize), pageSize),
                total,
                page,
                pageSize);
    }

    public InventorySummary summary() {
        return mapper.summary();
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

        List<InventoryStockRow> rows = mapper.exactStockForUpdate(
                materialId, warehouseId, safeLocationId, safeBatchNo);

        BigDecimal oldQuantity = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).getQuantity();
        BigDecimal newQuantity = oldQuantity.add(safeDelta);
        if (newQuantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "库存不足：物料 ID " + materialId + " 当前余额 "
                            + oldQuantity.stripTrailingZeros().toPlainString());
        }

        BigDecimal oldCost = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).getUnitCost();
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
            InventoryStockRow row = rows.get(0);
            if (newQuantity.compareTo(row.getLockedQuantity()) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "可用库存不足，存在已锁定库存");
            }
            mapper.updateStock(row.getId(), newQuantity, newCost, oldQuantity);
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

        List<InventoryStockRow> rows = mapper.fifoStockForUpdate(materialId, warehouseId);

        BigDecimal available = rows.stream()
                .map(row -> row.getQuantity().subtract(row.getLockedQuantity()))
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
        for (InventoryStockRow row : rows) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal availableInRow = row.getQuantity().subtract(row.getLockedQuantity());
            if (availableInRow.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal allocated = availableInRow.min(remaining);
            lastBalance = changeStockExact(
                    materialId,
                    warehouseId,
                    row.getLocationId(),
                    row.getBatchNo(),
                    allocated.negate(),
                    unitCost == null ? row.getUnitCost() : unitCost,
                    bizType,
                    bizNo,
                    bizId,
                    userId,
                    remark);
            remaining = remaining.subtract(allocated);
        }
        return lastBalance;
    }

    public List<MaterialStockView> materialStock(Long materialId) {
        if (materialId == null) {
            return Collections.emptyList();
        }
        return mapper.materialStock(materialId);
    }

    private String searchKeyword(String keyword) {
        return org.springframework.util.StringUtils.hasText(keyword)
                ? "%" + keyword.trim() + "%"
                : null;
    }
}
