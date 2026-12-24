package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.mapper.InventoryMapper;
import com.feitai.crm.mapper.WarehouseMapper;
import com.feitai.crm.model.inventory.InventoryLogView;
import com.feitai.crm.model.inventory.InventoryStockAllocation;
import com.feitai.crm.model.inventory.InventoryStockRow;
import com.feitai.crm.model.inventory.InventoryStockView;
import com.feitai.crm.model.inventory.InventorySummary;
import com.feitai.crm.model.inventory.MaterialStockView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class InventoryService {

    private static final List<String> QUALITY_STATUSES = Arrays.asList(
            "PENDING", "AVAILABLE", "BLOCKED", "REWORK", "SCRAP");

    private final InventoryMapper mapper;
    private final WarehouseMapper warehouseMapper;

    public InventoryService(
            InventoryMapper mapper,
            WarehouseMapper warehouseMapper) {
        this.mapper = mapper;
        this.warehouseMapper = warehouseMapper;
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
        InventorySummary summary = mapper.summary();
        summary.setUnitTotals(mapper.unitTotals());
        return summary;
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
        return changeStock(
                materialId,
                warehouseId,
                locationId,
                batchNo,
                delta,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark,
                "AVAILABLE",
                null,
                null);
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
            String remark,
            String qualityStatus,
            String qualityReferenceType,
            Long qualityReferenceId) {
        BigDecimal safeDelta = ErpSupport.decimal(delta);
        Long safeLocationId = locationId == null ? 0L : locationId;
        String safeBatchNo = ErpSupport.text(batchNo);
        if (safeDelta.compareTo(BigDecimal.ZERO) < 0
                && safeLocationId == 0L
                && safeBatchNo.isEmpty()) {
            requireAvailableMovement(qualityStatus);
            List<InventoryStockAllocation> allocations = consumeStockFifo(
                    materialId,
                    warehouseId,
                    safeDelta.negate(),
                    null,
                    bizType,
                    bizNo,
                    bizId,
                    userId,
                    remark);
            return allocations.isEmpty()
                    ? BigDecimal.ZERO
                    : allocations.get(allocations.size() - 1).getBalanceAfter();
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
                remark,
                qualityStatus,
                qualityReferenceType,
                qualityReferenceId);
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
        return changeStockExact(
                materialId,
                warehouseId,
                locationId,
                batchNo,
                delta,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark,
                "AVAILABLE",
                null,
                null);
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
            String remark,
            String requestedQualityStatus,
            String qualityReferenceType,
            Long qualityReferenceId) {
        Long safeLocationId = locationId == null ? 0L : locationId;
        String safeBatchNo = ErpSupport.text(batchNo);
        BigDecimal safeDelta = ErpSupport.decimal(delta);
        String qualityStatus = normalizeQualityStatus(requestedQualityStatus);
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
        if (safeDelta.compareTo(BigDecimal.ZERO) < 0) {
            requireAvailableMovement(qualityStatus);
            if (rows.isEmpty() || !"AVAILABLE".equals(
                    normalizeQualityStatus(rows.get(0).getQualityStatus()))) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "待检、隔离或不良库存不能出库，请先完成质量放行");
            }
        }
        if (!rows.isEmpty()
                && oldQuantity.compareTo(BigDecimal.ZERO) > 0
                && !qualityStatus.equals(
                        normalizeQualityStatus(rows.get(0).getQualityStatus()))) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "同一物料、库位和批次已存在其他质量状态的库存，请使用独立批次");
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
                    newCost,
                    qualityStatus,
                    qualityReferenceType,
                    qualityReferenceId);
        } else {
            InventoryStockRow row = rows.get(0);
            if (newQuantity.compareTo(row.getLockedQuantity()) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "可用库存不足，存在已锁定库存");
            }
            mapper.updateStock(
                    row.getId(),
                    newQuantity,
                    newCost,
                    oldQuantity,
                    qualityStatus,
                    qualityReferenceType,
                    qualityReferenceId);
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
    public BigDecimal increaseStockWithQualityHold(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            BigDecimal quantity,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            String qualityStage,
            Long sourceLineId,
            String qualitySourceNo,
            Long userId,
            String remark) {
        BigDecimal safeQuantity = ErpSupport.decimal(quantity);
        if (safeQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "入库数量必须大于 0");
        }
        if (!"IQC".equals(qualityStage) && !"FQC".equals(qualityStage)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的质检库存门禁环节");
        }
        String qualityReferenceType = "IQC".equals(qualityStage)
                ? "PURCHASE_RECEIPT" : "MO_FINISH";
        BigDecimal balance = changeStockExact(
                materialId,
                warehouseId,
                locationId,
                batchNo,
                safeQuantity,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark,
                "PENDING",
                qualityReferenceType,
                bizId);
        Long safeLocationId = locationId == null ? 0L : locationId;
        List<InventoryStockRow> rows = mapper.exactStockForUpdate(
                materialId,
                warehouseId,
                safeLocationId,
                ErpSupport.text(batchNo));
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "入库后未找到库存余额，无法建立质检冻结");
        }
        InventoryStockRow stock = rows.get(0);
        warehouseMapper.increaseLockedQuantity(stock.getId(), safeQuantity);
        warehouseMapper.insertFreeze(
                ErpSupport.documentNo("QH-" + qualityStage + "-"),
                stock.getId(),
                materialId,
                warehouseId,
                safeLocationId,
                ErpSupport.text(batchNo),
                "QC_" + qualityStage,
                safeQuantity,
                StringUtils.hasText(qualitySourceNo) ? qualitySourceNo.trim() : bizNo,
                sourceLineId,
                "待 " + qualityStage + " 检验放行",
                userId);
        return balance;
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
        List<InventoryStockAllocation> allocations = consumeStockFifo(
                materialId,
                warehouseId,
                quantity,
                unitCost,
                bizType,
                bizNo,
                bizId,
                userId,
                remark);
        return allocations.isEmpty()
                ? BigDecimal.ZERO
                : allocations.get(allocations.size() - 1).getBalanceAfter();
    }

    @Transactional
    public List<InventoryStockAllocation> consumeStockFifo(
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

        List<InventoryStockAllocation> allocations = new java.util.ArrayList<>();
        for (InventoryStockRow row : rows) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal availableInRow = row.getQuantity().subtract(row.getLockedQuantity());
            if (availableInRow.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal allocated = availableInRow.min(remaining);
            BigDecimal balanceAfter = changeStockExact(
                    materialId,
                    warehouseId,
                    row.getLocationId(),
                    row.getBatchNo(),
                    allocated.negate(),
                    row.getUnitCost(),
                    bizType,
                    bizNo,
                    bizId,
                    userId,
                    remark);
            allocations.add(new InventoryStockAllocation(
                    row.getId(),
                    row.getLocationId(),
                    row.getBatchNo(),
                    allocated,
                    row.getUnitCost(),
                    balanceAfter));
            remaining = remaining.subtract(allocated);
        }
        return allocations;
    }

    @Transactional
    public void changeQualityStatus(
            Long stockId,
            String requestedQualityStatus,
            String qualityReferenceType,
            Long qualityReferenceId) {
        String qualityStatus = normalizeQualityStatus(requestedQualityStatus);
        InventoryStockRow row = mapper.stockByIdForUpdate(stockId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存余额不存在");
        }
        mapper.updateQualityStatus(
                stockId,
                qualityStatus,
                qualityReferenceType,
                qualityReferenceId);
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

    private String normalizeQualityStatus(String value) {
        String status = org.springframework.util.StringUtils.hasText(value)
                ? value.trim().toUpperCase(java.util.Locale.ROOT)
                : "AVAILABLE";
        if (!QUALITY_STATUSES.contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库存质量状态不正确");
        }
        return status;
    }

    private void requireAvailableMovement(String qualityStatus) {
        if (!"AVAILABLE".equals(normalizeQualityStatus(qualityStatus))) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "待检、隔离或不良库存不能直接出库");
        }
    }
}
