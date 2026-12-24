package com.feitai.crm.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.WarehouseMapper;
import com.feitai.crm.model.warehouse.WarehouseAdjustment;
import com.feitai.crm.model.warehouse.WarehouseAdjustmentItem;
import com.feitai.crm.model.warehouse.WarehouseBalance;
import com.feitai.crm.model.warehouse.WarehouseBalanceOption;
import com.feitai.crm.model.warehouse.WarehouseCheck;
import com.feitai.crm.model.warehouse.WarehouseCheckDetail;
import com.feitai.crm.model.warehouse.WarehouseCheckItem;
import com.feitai.crm.model.warehouse.WarehouseCheckStock;
import com.feitai.crm.model.warehouse.WarehouseCheckUnitTotal;
import com.feitai.crm.model.warehouse.WarehouseFreeze;
import com.feitai.crm.model.warehouse.WarehouseLocation;
import com.feitai.crm.model.warehouse.WarehouseOtherIo;
import com.feitai.crm.model.warehouse.WarehouseOtherIoItem;
import com.feitai.crm.model.warehouse.WarehouseStockRow;
import com.feitai.crm.model.warehouse.WarehouseSummary;
import com.feitai.crm.model.warehouse.WarehouseTransfer;
import com.feitai.crm.model.warehouse.WarehouseTransferItem;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class WarehouseService {

    private static final List<String> OTHER_IO_TYPES = Arrays.asList(
            "REWORK_IN", "SCRAP_OUT", "SAMPLE_OUT", "OTHER_IN", "OTHER_OUT");

    private final WarehouseMapper warehouseMapper;
    private final InventoryService inventoryService;

    public WarehouseService(
            WarehouseMapper warehouseMapper,
            InventoryService inventoryService) {
        this.warehouseMapper = warehouseMapper;
        this.inventoryService = inventoryService;
    }

    public WarehouseSummary summary() {
        WarehouseSummary summary = warehouseMapper.summary();
        summary.setUnitTotals(warehouseMapper.unitTotals());
        return summary;
    }

    public PageResult<WarehouseBalance> balances(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        return new PageResult<>(
                warehouseMapper.balances(
                        search,
                        PageParams.offset(page, pageSize),
                        pageSize),
                warehouseMapper.countBalances(search),
                page,
                pageSize);
    }

    public List<WarehouseBalanceOption> balanceOptions(String keyword) {
        return warehouseMapper.balanceOptions(searchKeyword(keyword));
    }

    public List<WarehouseLocation> locations() {
        return warehouseMapper.locations();
    }

    @Transactional
    public WarehouseLocation createLocation(ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        normalizeLocationRequest(request);
        Integer duplicate = warehouseMapper.locationCodeCount(
                request.warehouseId,
                request.locationCode);
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        Long id = warehouseMapper.insertLocation(request);
        return location(id);
    }

    @Transactional
    public WarehouseLocation updateLocation(
            Long id,
            ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        requireLocation(id);
        normalizeLocationRequest(request);
        Long currentWarehouseId = warehouseMapper.locationWarehouseId(id);
        if (!request.warehouseId.equals(currentWarehouseId)) {
            Integer stockCount = warehouseMapper.locationStockCount(id);
            if (stockCount != null && stockCount > 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "该库位已有库存记录，不能直接变更所属仓库");
            }
        }
        Integer duplicate = warehouseMapper.locationCodeCountExcluding(
                request.warehouseId,
                request.locationCode,
                id);
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        warehouseMapper.updateLocation(id, request);
        return location(id);
    }

    public PageResult<WarehouseFreeze> freezes(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        return new PageResult<>(
                warehouseMapper.freezes(
                        search,
                        PageParams.offset(page, pageSize),
                        pageSize),
                warehouseMapper.countFreezes(search),
                page,
                pageSize);
    }

    @Transactional
    public WarehouseFreeze freeze(
            ErpDtos.WarehouseFreezeRequest request,
            CurrentUser user) {
        if (request.freezeType != null && request.freezeType.startsWith("QC_")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "质检类冻结由 IQC/FQC 流程自动维护，不能手工创建或解冻");
        }
        WarehouseStockRow stock = lockedStock(request.stockId);
        if (!"AVAILABLE".equals(stock.getQualityStatus())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "待检、隔离或不良库存不能执行普通冻结");
        }
        BigDecimal quantity = decimal(request.quantity);
        BigDecimal available = decimal(stock.getQuantity())
                .subtract(decimal(stock.getLockedQuantity()));
        if (quantity.compareTo(available) > 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "可用库存不足，当前最多可冻结 "
                            + available.stripTrailingZeros().toPlainString());
        }
        String freezeNo = ErpSupport.documentNo("FZ");
        warehouseMapper.increaseLockedQuantity(request.stockId, quantity);
        Long id = warehouseMapper.insertFreeze(
                freezeNo,
                request.stockId,
                stock.getMaterialId(),
                stock.getWarehouseId(),
                stock.getLocationId(),
                safeText(stock.getBatchNo()),
                request.freezeType,
                quantity,
                request.sourceNo,
                null,
                request.remark,
                user.userId);
        writeAuditLog(
                stock,
                BigDecimal.ZERO,
                "FREEZE",
                freezeNo,
                id,
                user.userId,
                "库存冻结：" + request.freezeType);
        return requireDocument(
                warehouseMapper.freezeById(id),
                "冻结记录保存失败");
    }

    @Transactional
    public WarehouseFreeze unfreeze(
            Long freezeId,
            ErpDtos.WarehouseUnfreezeRequest request,
            CurrentUser user) {
        WarehouseFreeze freeze = warehouseMapper.lockedFreeze(freezeId);
        if (freeze == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "冻结记录不存在");
        }
        if (!"ACTIVE".equals(freeze.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "该冻结记录已经全部解冻");
        }
        if (isQualityHold(freeze.getFreezeType())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "质检冻结只能通过 IQC/FQC 检验放行或隔离流程处理");
        }
        BigDecimal quantity = decimal(request.quantity);
        BigDecimal remaining = decimal(freeze.getQuantity());
        if (quantity.compareTo(remaining) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "解冻数量不能超过当前冻结数量");
        }
        Long stockId = freeze.getStockId();
        WarehouseStockRow stock = lockedStock(stockId);
        BigDecimal lockedQuantity = decimal(stock.getLockedQuantity());
        if (quantity.compareTo(lockedQuantity) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "库存锁定量异常，请检查冻结明细");
        }
        BigDecimal newRemaining = remaining.subtract(quantity);
        warehouseMapper.decreaseLockedQuantity(stockId, quantity);
        warehouseMapper.updateFreeze(
                freezeId,
                newRemaining,
                newRemaining.compareTo(BigDecimal.ZERO) == 0 ? "RELEASED" : "ACTIVE",
                newRemaining.compareTo(BigDecimal.ZERO) == 0
                        ? new java.sql.Timestamp(System.currentTimeMillis())
                        : null,
                newRemaining.compareTo(BigDecimal.ZERO) == 0 ? user.userId : null);
        String unfreezeNo = ErpSupport.documentNo("UF");
        writeAuditLog(
                stock,
                BigDecimal.ZERO,
                "UNFREEZE",
                unfreezeNo,
                freezeId,
                user.userId,
                request.remark);
        return requireDocument(
                warehouseMapper.freezeById(freezeId),
                "冻结记录不存在");
    }

    @Transactional
    public WarehouseFreeze disposeQualityHold(
            Long freezeId,
            ErpDtos.WarehouseQualityDispositionRequest request,
            CurrentUser user) {
        WarehouseFreeze freeze = warehouseMapper.lockedFreeze(freezeId);
        if (freeze == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "隔离冻结记录不存在");
        }
        if (!"ACTIVE".equals(freeze.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "该隔离冻结记录已经处置");
        }
        if (!isQuarantineHold(freeze.getFreezeType())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有隔离冻结记录可以执行返工、报废或重新放行");
        }
        BigDecimal quantity = decimal(freeze.getQuantity());
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.CONFLICT, "隔离冻结数量必须大于 0");
        }
        WarehouseStockRow stock = lockedStock(freeze.getStockId());
        if (decimal(stock.getLockedQuantity()).compareTo(quantity) < 0) {
            throw new ApiException(HttpStatus.CONFLICT, "库存锁定量异常，无法处置隔离品");
        }
        if (decimal(stock.getQuantity()).compareTo(quantity) != 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "隔离冻结必须覆盖整批库存后才能执行处置，请先完成库存拆分");
        }

        String action = normalizeDispositionAction(request.action);
        String remark = StringUtils.hasText(request.remark)
                ? request.remark.trim()
                : "隔离库存处置：" + action;
        warehouseMapper.decreaseLockedQuantity(freeze.getStockId(), quantity);
        if ("SCRAP".equals(action)) {
            int changed = warehouseMapper.decreaseStockQuantity(
                    freeze.getStockId(), quantity);
            if (changed != 1) {
                throw new ApiException(HttpStatus.CONFLICT, "报废库存扣减失败");
            }
            inventoryService.changeQualityStatus(
                    freeze.getStockId(), "SCRAP", "QUALITY_DISPOSITION", freeze.getId());
        } else {
            inventoryService.changeQualityStatus(
                    freeze.getStockId(),
                    "RELEASE".equals(action) ? "AVAILABLE" : "REWORK",
                    "QUALITY_DISPOSITION",
                    freeze.getId());
        }
        warehouseMapper.updateFreeze(
                freeze.getId(),
                BigDecimal.ZERO,
                "RELEASED",
                new java.sql.Timestamp(System.currentTimeMillis()),
                user.userId);

        WarehouseStockRow auditedStock = lockedStock(freeze.getStockId());
        writeAuditLog(
                auditedStock,
                "SCRAP".equals(action) ? quantity.negate() : BigDecimal.ZERO,
                "QUALITY_" + action,
                ErpSupport.documentNo("QD"),
                freeze.getId(),
                user.userId,
                remark);
        return requireDocument(
                warehouseMapper.freezeById(freeze.getId()),
                "隔离冻结记录不存在");
    }

    @Transactional
    public int releaseQualityHolds(
            String stage,
            String sourceNo,
            Long sourceLineId,
            Long userId,
            String remark) {
        String freezeType = qualityFreezeType(stage);
        return releaseQualityHoldsByType(
                freezeType, sourceNo, sourceLineId, userId, remark);
    }

    @Transactional
    public int quarantineQualityHolds(
            String stage,
            String sourceNo,
            Long sourceLineId,
            Long userId,
            String remark) {
        String freezeType = qualityFreezeType(stage);
        String quarantineType = freezeType + "_QUARANTINE";
        List<WarehouseFreeze> holds = warehouseMapper.activeQualityHoldsForUpdate(
                freezeType, sourceNo, sourceLineId);
        for (WarehouseFreeze hold : holds) {
            inventoryService.changeQualityStatus(
                    hold.getStockId(), "BLOCKED", quarantineType, hold.getId());
            warehouseMapper.updateFreezeType(hold.getId(), quarantineType);
            WarehouseStockRow stock = lockedStock(hold.getStockId());
            writeAuditLog(
                    stock,
                    BigDecimal.ZERO,
                    "QC_QUARANTINE",
                    ErpSupport.documentNo("QIQ"),
                    hold.getId(),
                    userId,
                    remark);
        }
        return holds.size();
    }

    public PageResult<WarehouseTransfer> transfers(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        return new PageResult<>(
                warehouseMapper.transfers(
                        search,
                        PageParams.offset(page, pageSize),
                        pageSize),
                warehouseMapper.countTransfers(search),
                page,
                pageSize);
    }

    @Transactional
    public WarehouseTransfer createTransfer(
            ErpDtos.WarehouseTransferRequest request,
            CurrentUser user) {
        requireWarehouse(request.fromWarehouseId);
        requireWarehouse(request.toWarehouseId);
        BigDecimal total = BigDecimal.ZERO;
        List<WarehouseTransferItem> lines = new ArrayList<>();
        int lineNo = 10;
        for (ErpDtos.WarehouseTransferItemRequest item : request.items) {
            requireMaterial(item.materialId);
            Long fromLocationId = safeLocationId(item.fromLocationId);
            Long toLocationId = safeLocationId(item.toLocationId);
            validateLocation(request.fromWarehouseId, fromLocationId);
            validateLocation(request.toWarehouseId, toLocationId);
            String batchNo = ErpSupport.text(item.batchNo);
            if (request.fromWarehouseId.equals(request.toWarehouseId)
                    && fromLocationId.equals(toLocationId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "调出仓库和库位不能与调入完全相同");
            }
            BigDecimal quantity = decimal(item.quantity);
            validatePositive(quantity, "调拨数量必须大于 0");
            BigDecimal available = stockAvailable(
                    item.materialId, request.fromWarehouseId, fromLocationId, batchNo);
            if (available.compareTo(quantity) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "调出库存不足，当前可用 "
                                + available.stripTrailingZeros().toPlainString());
            }
            BigDecimal unitCost = currentCost(
                    item.materialId, request.fromWarehouseId, fromLocationId, batchNo);
            lines.add(WarehouseTransferItem.builder()
                    .materialId(item.materialId)
                    .fromLocationId(fromLocationId)
                    .toLocationId(toLocationId)
                    .batchNo(batchNo)
                    .quantity(quantity)
                    .unitCost(unitCost)
                    .remark(item.remark)
                    .lineNo(lineNo)
                    .build());
            total = total.add(quantity);
            lineNo += 10;
        }
        String transferNo = ErpSupport.documentNo("TR");
        Long id = warehouseMapper.insertTransfer(
                transferNo,
                ErpSupport.dateOrToday(request.transferDate),
                request.fromWarehouseId,
                request.toWarehouseId,
                total,
                request.remark,
                user.userId);
        for (WarehouseTransferItem line : lines) {
            warehouseMapper.insertTransferItem(
                    id,
                    line.getLineNo(),
                    line.getMaterialId(),
                    line.getFromLocationId(),
                    line.getToLocationId(),
                    line.getBatchNo(),
                    line.getQuantity(),
                    line.getUnitCost(),
                    line.getRemark());
        }
        return requireDocument(
                warehouseMapper.transferById(id),
                "调拨单保存失败");
    }

    @Transactional
    public WarehouseTransfer postTransfer(Long id, CurrentUser user) {
        WarehouseTransfer transfer = lockedTransfer(id);
        if (!"DRAFT".equals(transfer.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调拨单可以过账");
        }
        Long fromWarehouseId = transfer.getFromWarehouseId();
        Long toWarehouseId = transfer.getToWarehouseId();
        String transferNo = transfer.getTransferNo();
        List<WarehouseTransferItem> items = transferItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "调拨单没有明细");
        }
        for (WarehouseTransferItem item : items) {
            Long materialId = item.getMaterialId();
            Long fromLocationId = item.getFromLocationId();
            Long toLocationId = item.getToLocationId();
            String batchNo = safeText(item.getBatchNo());
            BigDecimal quantity = decimal(item.getQuantity());
            BigDecimal available = stockAvailable(
                    materialId, fromWarehouseId, fromLocationId, batchNo);
            if (available.compareTo(quantity) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "调出库存不足：" + item.getMaterialCode());
            }
            BigDecimal unitCost = currentCost(
                    materialId, fromWarehouseId, fromLocationId, batchNo);
            inventoryService.changeStockExact(
                    materialId,
                    fromWarehouseId,
                    fromLocationId,
                    batchNo,
                    quantity.negate(),
                    unitCost,
                    "TRANSFER_OUT",
                    transferNo,
                    id,
                    user.userId,
                    "库存调拨-调出");
            inventoryService.changeStockExact(
                    materialId,
                    toWarehouseId,
                    toLocationId,
                    batchNo,
                    quantity,
                    unitCost,
                    "TRANSFER_IN",
                    transferNo,
                    id,
                    user.userId,
                    "库存调拨-调入");
        }
        warehouseMapper.postTransfer(id, user.userId);
        return requireDocument(
                warehouseMapper.transferById(id),
                "调拨单不存在");
    }

    @Transactional
    public WarehouseTransfer reverseTransfer(
            Long id,
            ErpDtos.WarehouseTransferReverseRequest request,
            CurrentUser user) {
        WarehouseTransfer transfer = lockedTransfer(id);
        if (!"POSTED".equals(transfer.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账调拨单可以冲销");
        }
        Long fromWarehouseId = transfer.getFromWarehouseId();
        Long toWarehouseId = transfer.getToWarehouseId();
        String transferNo = transfer.getTransferNo();
        List<WarehouseTransferItem> items = transferItems(id);
        for (WarehouseTransferItem item : items) {
            Long materialId = item.getMaterialId();
            Long fromLocationId = item.getFromLocationId();
            Long toLocationId = item.getToLocationId();
            String batchNo = safeText(item.getBatchNo());
            BigDecimal quantity = decimal(item.getQuantity());
            BigDecimal available = stockAvailable(
                    materialId, toWarehouseId, toLocationId, batchNo);
            if (available.compareTo(quantity) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "调入仓库可用库存不足，不能冲销：" + item.getMaterialCode());
            }
            BigDecimal unitCost = currentCost(
                    materialId, toWarehouseId, toLocationId, batchNo);
            inventoryService.changeStockExact(
                    materialId,
                    toWarehouseId,
                    toLocationId,
                    batchNo,
                    quantity.negate(),
                    unitCost,
                    "TRANSFER_REVERSE_OUT",
                    transferNo + "-REV",
                    id,
                    user.userId,
                    "调拨冲销-扣回调入");
            inventoryService.changeStockExact(
                    materialId,
                    fromWarehouseId,
                    fromLocationId,
                    batchNo,
                    quantity,
                    unitCost,
                    "TRANSFER_REVERSE_IN",
                    transferNo + "-REV",
                    id,
                    user.userId,
                    "调拨冲销-归还调出");
        }
        warehouseMapper.reverseTransfer(
                id,
                user.userId,
                StringUtils.hasText(request.reason)
                        ? request.reason.trim()
                        : "调拨单冲销");
        return requireDocument(
                warehouseMapper.transferById(id),
                "调拨单不存在");
    }

    public PageResult<WarehouseCheck> checks(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        List<WarehouseCheck> rows = warehouseMapper.checks(
                search,
                PageParams.offset(page, pageSize),
                pageSize);
        attachCheckUnitTotals(rows);
        return new PageResult<>(
                rows,
                warehouseMapper.countChecks(search),
                page,
                pageSize);
    }

    public WarehouseCheckDetail checkDetail(Long id) {
        WarehouseCheckDetail result = requireDocument(
                warehouseMapper.checkById(id),
                "盘点单不存在");
        result.setItems(warehouseMapper.checkItems(id));
        attachCheckUnitTotals(Collections.singletonList(result));
        return result;
    }

    @Transactional
    public WarehouseCheckDetail createCheck(
            ErpDtos.WarehouseCheckRequest request,
            CurrentUser user) {
        requireWarehouse(request.warehouseId);
        Long locationId = safeLocationId(request.locationId);
        validateLocation(request.warehouseId, locationId);
        List<WarehouseCheckStock> stocks =
                warehouseMapper.checkStocks(request.warehouseId, locationId);
        if (stocks.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "所选范围内没有可盘点的库存");
        }
        String checkNo = ErpSupport.documentNo("CK");
        Long id = warehouseMapper.insertCheck(
                checkNo,
                ErpSupport.dateOrToday(request.checkDate),
                request.warehouseId,
                locationId,
                request.remark,
                user.userId);
        int lineNo = 10;
        for (WarehouseCheckStock stock : stocks) {
            warehouseMapper.insertCheckItem(
                    id,
                    stock.getId(),
                    lineNo,
                    stock.getMaterialId(),
                    stock.getWarehouseId(),
                    stock.getLocationId(),
                    safeText(stock.getBatchNo()),
                    decimal(stock.getQuantity()));
            lineNo += 10;
        }
        return checkDetail(id);
    }

    @Transactional
    public WarehouseCheckDetail saveCheck(
            Long id,
            ErpDtos.WarehouseCheckSaveRequest request,
            CurrentUser user) {
        WarehouseCheck check = lockedCheck(id);
        if (!"DRAFT".equals(check.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿盘点单可以录入");
        }
        for (ErpDtos.WarehouseCheckItemRequest item : request.items) {
            WarehouseCheckItem stored =
                    warehouseMapper.checkItemForUpdate(item.id, id);
            if (stored == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "盘点明细不存在");
            }
            BigDecimal actual = decimal(item.actualQuantity);
            BigDecimal difference = actual.subtract(decimal(stored.getBookQuantity()));
            warehouseMapper.updateCheckItem(
                    item.id,
                    actual,
                    difference,
                    differenceResult(difference),
                    item.remark);
        }
        BigDecimal totalActual = warehouseMapper.checkActualTotal(id);
        BigDecimal totalDifference = warehouseMapper.checkDifferenceTotal(id);
        boolean submit = Boolean.TRUE.equals(request.submit);
        if (submit) {
            Integer unrecorded = warehouseMapper.countUnrecordedCheckItems(id);
            if (unrecorded != null && unrecorded > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "仍有盘点明细未录入实盘数量");
            }
        }
        warehouseMapper.updateCheckTotals(
                id,
                decimal(totalActual),
                decimal(totalDifference),
                submit ? "SUBMITTED" : "DRAFT",
                submit ? user.userId : null,
                submit ? new java.sql.Timestamp(System.currentTimeMillis()) : null);
        return checkDetail(id);
    }

    @Transactional
    public WarehouseCheckDetail postCheck(Long id, CurrentUser user) {
        WarehouseCheck check = lockedCheck(id);
        if (!"SUBMITTED".equals(check.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已提交的盘点单可以审核");
        }
        List<WarehouseCheckItem> items = warehouseMapper.postCheckItems(id);
        String adjustNo = ErpSupport.documentNo("ADJ");
        Long adjustId = warehouseMapper.insertAdjustmentFromCheck(
                adjustNo,
                id,
                "盘点单 " + check.getCheckNo() + " 自动生成",
                user.userId);
        BigDecimal totalAdjustment = BigDecimal.ZERO;
        int lineNo = 10;
        for (WarehouseCheckItem item : items) {
            Long stockId = item.getStockId();
            WarehouseStockRow stock = lockedStock(stockId);
            BigDecimal currentQuantity = decimal(stock.getQuantity());
            BigDecimal bookQuantity = decimal(item.getBookQuantity());
            if (currentQuantity.compareTo(bookQuantity) != 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "盘点期间库存已发生变化，请重新创建盘点单：" + item.getMaterialId());
            }
            BigDecimal actualQuantity = decimal(item.getActualQuantity());
            BigDecimal difference = actualQuantity.subtract(bookQuantity);
            if (difference.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            BigDecimal unitCost = decimal(stock.getUnitCost());
            inventoryService.changeStockExact(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    safeText(item.getBatchNo()),
                    difference,
                    unitCost,
                    difference.compareTo(BigDecimal.ZERO) > 0 ? "CHECK_SURPLUS" : "CHECK_SHORTAGE",
                    check.getCheckNo(),
                    id,
                    user.userId,
                    "库存盘点差异调整");
            warehouseMapper.insertAdjustmentItem(
                    adjustId,
                    lineNo,
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    safeText(item.getBatchNo()),
                    difference,
                    unitCost,
                    difference.compareTo(BigDecimal.ZERO) > 0 ? "盘盈" : "盘亏");
            totalAdjustment = totalAdjustment.add(difference);
            lineNo += 10;
        }
        warehouseMapper.postAdjustment(
                adjustId,
                totalAdjustment,
                user.userId);
        warehouseMapper.postCheck(id, user.userId);
        return checkDetail(id);
    }

    @Transactional
    public void cancelCheck(Long id) {
        WarehouseCheck check = lockedCheck(id);
        if (!"DRAFT".equals(check.getStatus()) && !"SUBMITTED".equals(check.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前盘点单不能取消");
        }
        warehouseMapper.cancelCheck(id);
    }

    public PageResult<WarehouseOtherIo> otherIo(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        return new PageResult<>(
                warehouseMapper.otherIo(
                        search,
                        PageParams.offset(page, pageSize),
                        pageSize),
                warehouseMapper.countOtherIo(search),
                page,
                pageSize);
    }

    @Transactional
    public WarehouseOtherIo createOtherIo(
            ErpDtos.WarehouseOtherIoRequest request,
            CurrentUser user) {
        requireOtherIoType(request.ioType);
        BigDecimal total = BigDecimal.ZERO;
        int lineNo = 10;
        for (ErpDtos.WarehouseOtherIoItemRequest item : request.items) {
            requireMaterial(item.materialId);
            requireWarehouse(item.warehouseId);
            Long locationId = safeLocationId(item.locationId);
            validateLocation(item.warehouseId, locationId);
            total = total.add(decimal(item.quantity));
        }
        String ioNo = documentPrefix(request.ioType) + ErpSupport.documentNo("");
        Long id = warehouseMapper.insertOtherIo(
                ioNo,
                request.ioType,
                ErpSupport.dateOrToday(request.businessDate),
                request.sourceNo,
                total,
                request.remark,
                user.userId);
        for (ErpDtos.WarehouseOtherIoItemRequest item : request.items) {
            warehouseMapper.insertOtherIoItem(
                    id,
                    lineNo,
                    item.materialId,
                    item.warehouseId,
                    safeLocationId(item.locationId),
                    ErpSupport.text(item.batchNo),
                    item.quantity,
                    decimal(item.unitCost),
                    item.remark);
            lineNo += 10;
        }
        return requireDocument(
                warehouseMapper.otherIoById(id),
                "其他出入库单保存失败");
    }

    @Transactional
    public WarehouseOtherIo postOtherIo(Long id, CurrentUser user) {
        WarehouseOtherIo document = lockedOtherIo(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿单据可以审核");
        }
        String ioType = document.getIoType();
        String ioNo = document.getIoNo();
        BigDecimal direction = isInbound(ioType) ? BigDecimal.ONE : BigDecimal.ONE.negate();
        List<WarehouseOtherIoItem> items = warehouseMapper.otherIoItems(id);
        for (WarehouseOtherIoItem item : items) {
            BigDecimal quantity = decimal(item.getQuantity()).multiply(direction);
            BigDecimal unitCost = decimal(item.getUnitCost());
            if (unitCost.compareTo(BigDecimal.ZERO) == 0) {
                unitCost = currentCost(
                        item.getMaterialId(),
                        item.getWarehouseId(),
                        item.getLocationId(),
                        safeText(item.getBatchNo()));
            }
            inventoryService.changeStock(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    safeText(item.getBatchNo()),
                    quantity,
                    unitCost,
                    ioType,
                    ioNo,
                    id,
                    user.userId,
                    ioTypeLabel(ioType));
        }
        warehouseMapper.postOtherIo(id, user.userId);
        return requireDocument(
                warehouseMapper.otherIoById(id),
                "其他出入库单不存在");
    }

    @Transactional
    public void cancelOtherIo(Long id) {
        WarehouseOtherIo document = lockedOtherIo(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿单据可以作废");
        }
        warehouseMapper.cancelOtherIo(id);
    }

    public PageResult<WarehouseAdjustment> adjustments(
            Integer requestedPage,
            Integer requestedPageSize,
            String keyword) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        return new PageResult<>(
                warehouseMapper.adjustments(
                        search,
                        PageParams.offset(page, pageSize),
                        pageSize),
                warehouseMapper.countAdjustments(search),
                page,
                pageSize);
    }

    @Transactional
    public WarehouseAdjustment createAdjustment(
            ErpDtos.WarehouseAdjustRequest request,
            CurrentUser user) {
        BigDecimal total = BigDecimal.ZERO;
        int lineNo = 10;
        for (ErpDtos.WarehouseAdjustItemRequest item : request.items) {
            requireMaterial(item.materialId);
            requireWarehouse(item.warehouseId);
            validateLocation(item.warehouseId, safeLocationId(item.locationId));
            if (decimal(item.quantity).compareTo(BigDecimal.ZERO) == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "调整数量不能为 0");
            }
            total = total.add(decimal(item.quantity));
        }
        String adjustNo = ErpSupport.documentNo("ADJ");
        Long id = warehouseMapper.insertAdjustment(
                adjustNo,
                ErpSupport.dateOrToday(request.adjustDate),
                total,
                request.remark,
                user.userId);
        for (ErpDtos.WarehouseAdjustItemRequest item : request.items) {
            warehouseMapper.insertAdjustmentItem(
                    id,
                    lineNo,
                    item.materialId,
                    item.warehouseId,
                    safeLocationId(item.locationId),
                    ErpSupport.text(item.batchNo),
                    item.quantity,
                    decimal(item.unitCost),
                    item.remark);
            lineNo += 10;
        }
        return requireDocument(
                warehouseMapper.adjustmentById(id),
                "库存调整单保存失败");
    }

    @Transactional
    public WarehouseAdjustment postAdjustment(Long id, CurrentUser user) {
        WarehouseAdjustment document = lockedAdjustment(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调整单可以确认");
        }
        String adjustNo = document.getAdjustNo();
        List<WarehouseAdjustmentItem> items = warehouseMapper.adjustmentItems(id);
        for (WarehouseAdjustmentItem item : items) {
            BigDecimal quantity = decimal(item.getQuantity());
            BigDecimal unitCost = decimal(item.getUnitCost());
            if (unitCost.compareTo(BigDecimal.ZERO) == 0) {
                unitCost = currentCost(
                        item.getMaterialId(),
                        item.getWarehouseId(),
                        item.getLocationId(),
                        safeText(item.getBatchNo()));
            }
            inventoryService.changeStockExact(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    safeText(item.getBatchNo()),
                    quantity,
                    unitCost,
                    quantity.compareTo(BigDecimal.ZERO) > 0 ? "ADJUSTMENT_IN" : "ADJUSTMENT_OUT",
                    adjustNo,
                    id,
                    user.userId,
                    "手工库存调整");
        }
        warehouseMapper.updateAdjustmentPosted(id, user.userId);
        return requireDocument(
                warehouseMapper.adjustmentById(id),
                "库存调整单不存在");
    }

    @Transactional
    public void cancelAdjustment(Long id) {
        WarehouseAdjustment document = lockedAdjustment(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调整单可以作废");
        }
        warehouseMapper.cancelAdjustment(id);
    }

    private WarehouseStockRow lockedStock(Long stockId) {
        WarehouseStockRow stock = warehouseMapper.lockedStock(stockId);
        if (stock == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存余额不存在");
        }
        return stock;
    }

    private WarehouseTransfer lockedTransfer(Long id) {
        WarehouseTransfer transfer = warehouseMapper.lockedTransfer(id);
        if (transfer == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "调拨单不存在");
        }
        return transfer;
    }

    private List<WarehouseTransferItem> transferItems(Long transferId) {
        return warehouseMapper.transferItems(transferId);
    }

    private WarehouseCheck lockedCheck(Long id) {
        WarehouseCheck check = warehouseMapper.lockedCheck(id);
        if (check == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "盘点单不存在");
        }
        return check;
    }

    private WarehouseOtherIo lockedOtherIo(Long id) {
        WarehouseOtherIo document = warehouseMapper.lockedOtherIo(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "其他出入库单不存在");
        }
        return document;
    }

    private WarehouseAdjustment lockedAdjustment(Long id) {
        WarehouseAdjustment document = warehouseMapper.lockedAdjustment(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存调整单不存在");
        }
        return document;
    }

    private BigDecimal stockAvailable(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo) {
        return decimal(warehouseMapper.stockAvailable(
                materialId,
                warehouseId,
                locationId,
                batchNo));
    }

    private BigDecimal currentCost(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo) {
        BigDecimal value = warehouseMapper.currentUnitCost(
                materialId,
                warehouseId,
                locationId,
                batchNo);
        if (value != null) {
            return decimal(value);
        }
        return decimal(warehouseMapper.materialStandardCost(materialId));
    }

    private void writeAuditLog(
            WarehouseStockRow stock,
            BigDecimal quantityChange,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        warehouseMapper.insertStockLog(
                bizType,
                bizNo,
                bizId,
                stock.getMaterialId(),
                stock.getWarehouseId(),
                stock.getLocationId(),
                safeText(stock.getBatchNo()),
                quantityChange,
                decimal(stock.getQuantity()),
                decimal(stock.getUnitCost()),
                remark,
                userId);
    }

    private void requireMaterial(Long id) {
        Integer count = warehouseMapper.countMaterial(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料不存在或已停用");
        }
    }

    private void requireWarehouse(Long id) {
        Integer count = warehouseMapper.countWarehouse(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    private void validateLocation(Long warehouseId, Long locationId) {
        if (locationId == null || locationId == 0L) {
            return;
        }
        Integer count = warehouseMapper.countLocation(warehouseId, locationId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库位不属于所选仓库或已停用");
        }
    }

    private void requireOtherIoType(String ioType) {
        if (!OTHER_IO_TYPES.contains(ioType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "其他出入库类型不正确");
        }
    }

    private void validatePositive(BigDecimal value, String message) {
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private String differenceResult(BigDecimal difference) {
        int comparison = difference.compareTo(BigDecimal.ZERO);
        return comparison > 0 ? "SURPLUS" : comparison < 0 ? "SHORTAGE" : "MATCH";
    }

    private boolean isInbound(String ioType) {
        return "REWORK_IN".equals(ioType) || "OTHER_IN".equals(ioType);
    }

    private String ioTypeLabel(String ioType) {
        switch (ioType) {
            case "REWORK_IN":
                return "返工入库";
            case "SCRAP_OUT":
                return "报废出库";
            case "SAMPLE_OUT":
                return "样品出库";
            case "OTHER_IN":
                return "其他入库";
            case "OTHER_OUT":
                return "其他出库";
            default:
                return ioType;
        }
    }

    private String documentPrefix(String ioType) {
        if ("REWORK_IN".equals(ioType)) {
            return "RI";
        }
        if ("SCRAP_OUT".equals(ioType)) {
            return "SC";
        }
        if ("SAMPLE_OUT".equals(ioType)) {
            return "SP";
        }
        return "OI";
    }

    private WarehouseLocation location(Long id) {
        for (WarehouseLocation location : locations()) {
            if (id.equals(location.getId())) {
                return location;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "库位不存在");
    }

    private void attachCheckUnitTotals(List<? extends WarehouseCheck> checks) {
        if (checks == null || checks.isEmpty()) {
            return;
        }
        List<Long> checkIds = new ArrayList<>();
        for (WarehouseCheck check : checks) {
            checkIds.add(check.getId());
        }
        List<WarehouseCheckUnitTotal> totals =
                warehouseMapper.checkTotalsByCheckIds(checkIds);
        for (WarehouseCheck check : checks) {
            List<WarehouseCheckUnitTotal> unitTotals = new ArrayList<>();
            for (WarehouseCheckUnitTotal total : totals) {
                if (check.getId().equals(total.getCheckId())) {
                    unitTotals.add(total);
                }
            }
            check.setUnitTotals(unitTotals);
        }
    }

    private <T> T requireDocument(T document, String message) {
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, message);
        }
        return document;
    }

    private int releaseQualityHoldsByType(
            String freezeType,
            String sourceNo,
            Long sourceLineId,
            Long userId,
            String remark) {
        List<WarehouseFreeze> holds = warehouseMapper.activeQualityHoldsForUpdate(
                freezeType, sourceNo, sourceLineId);
        int released = 0;
        for (WarehouseFreeze hold : holds) {
            BigDecimal remaining = decimal(hold.getQuantity());
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            inventoryService.changeQualityStatus(
                    hold.getStockId(), "AVAILABLE", freezeType, hold.getId());
            WarehouseStockRow stock = lockedStock(hold.getStockId());
            if (remaining.compareTo(decimal(stock.getLockedQuantity())) > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "库存锁定量异常，请检查质检冻结明细");
            }
            warehouseMapper.decreaseLockedQuantity(hold.getStockId(), remaining);
            warehouseMapper.updateFreeze(
                    hold.getId(),
                    BigDecimal.ZERO,
                    "RELEASED",
                    new java.sql.Timestamp(System.currentTimeMillis()),
                    userId);
            writeAuditLog(
                    stock,
                    BigDecimal.ZERO,
                    "QC_RELEASE",
                    ErpSupport.documentNo("QRL"),
                    hold.getId(),
                    userId,
                    remark);
            released++;
        }
        return released;
    }

    private void normalizeLocationRequest(ErpDtos.WarehouseLocationRequest request) {
        request.locationCode = request.locationCode == null ? "" : request.locationCode.trim();
        request.locationName = request.locationName == null ? "" : request.locationName.trim();
        request.controlLevel = StringUtils.hasText(request.controlLevel)
                ? request.controlLevel.trim() : "NORMAL";
        request.inventoryCycle = StringUtils.hasText(request.inventoryCycle)
                ? request.inventoryCycle.trim() : null;
        String[] segments = request.locationCode.split("-");
        if (!StringUtils.hasText(request.zoneCode) && segments.length > 0) {
            request.zoneCode = trimToNull(segments[0]);
        }
        if (!StringUtils.hasText(request.aisleNo) && segments.length > 1) {
            request.aisleNo = trimToNull(segments[1]);
        }
        if (!StringUtils.hasText(request.rackNo) && segments.length > 2) {
            request.rackNo = trimToNull(segments[2]);
        }
        if (!StringUtils.hasText(request.levelNo) && segments.length > 3) {
            request.levelNo = trimToNull(segments[3]);
        }
        if (!StringUtils.hasText(request.binNo) && segments.length > 4) {
            request.binNo = trimToNull(segments[4]);
        }
        if (request.temperatureMin != null
                && request.temperatureMax != null
                && request.temperatureMin.compareTo(request.temperatureMax) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库位温度下限不能高于上限");
        }
        if (request.humidityMin != null
                && request.humidityMax != null
                && request.humidityMin.compareTo(request.humidityMax) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库位湿度下限不能高于上限");
        }
    }

    private String qualityFreezeType(String stage) {
        if ("IQC".equals(stage) || "FQC".equals(stage)) {
            return "QC_" + stage;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "当前质检环节不维护库存冻结");
    }

    private boolean isQualityHold(String freezeType) {
        return freezeType != null
                && (freezeType.startsWith("QC_IQC") || freezeType.startsWith("QC_FQC"));
    }

    private boolean isQuarantineHold(String freezeType) {
        return isQualityHold(freezeType)
                && freezeType.endsWith("_QUARANTINE");
    }

    private String normalizeDispositionAction(String value) {
        String action = StringUtils.hasText(value)
                ? value.trim().toUpperCase(java.util.Locale.ROOT)
                : "";
        if (Arrays.asList("RELEASE", "REWORK", "SCRAP").contains(action)) {
            return action;
        }
        throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "隔离品处置方式仅支持 RELEASE、REWORK、SCRAP");
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String searchKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? "%" + keyword.trim() + "%" : null;
    }

    private void requireLocation(Long id) {
        Integer count = warehouseMapper.countLocationById(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库位不存在");
        }
    }

    private Long safeLocationId(Long value) {
        return value == null ? 0L : value;
    }

    private BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String safeText(String value) {
        return value == null ? "" : value.trim();
    }
}
