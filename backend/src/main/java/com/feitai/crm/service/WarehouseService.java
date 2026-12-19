package com.feitai.crm.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.WarehouseMapper;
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

    public Map<String, Object> summary() {
        List<Map<String, Object>> stocks = inventoryService.list();
        BigDecimal totalQuantity = BigDecimal.ZERO;
        BigDecimal availableQuantity = BigDecimal.ZERO;
        BigDecimal frozenQuantity = BigDecimal.ZERO;
        BigDecimal stockValue = BigDecimal.ZERO;
        for (Map<String, Object> stock : stocks) {
            totalQuantity = totalQuantity.add(decimal(stock.get("quantity")));
            availableQuantity = availableQuantity.add(decimal(stock.get("availableQuantity")));
            frozenQuantity = frozenQuantity.add(decimal(stock.get("lockedQuantity")));
            stockValue = stockValue.add(decimal(stock.get("stockAmount")));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stockLineCount", stocks.size());
        result.put("totalQuantity", totalQuantity);
        result.put("availableQuantity", availableQuantity);
        result.put("frozenQuantity", frozenQuantity);
        result.put("stockValue", stockValue);
        result.put("activeFreezeCount", warehouseMapper.countActiveFreezes());
        result.put("draftTransferCount", warehouseMapper.countDraftTransfers());
        result.put("pendingCheckCount", warehouseMapper.countPendingChecks());
        result.put("draftOtherIoCount", warehouseMapper.countDraftOtherIo());
        result.put("draftAdjustmentCount", warehouseMapper.countDraftAdjustments());
        return result;
    }

    public List<Map<String, Object>> balances() {
        return inventoryService.list();
    }

    public List<Map<String, Object>> locations() {
        return warehouseMapper.locations();
    }

    @Transactional
    public Map<String, Object> createLocation(ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        Integer duplicate = warehouseMapper.locationCodeCount(
                request.warehouseId,
                request.locationCode.trim());
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        Long id = warehouseMapper.insertLocation(
                request.warehouseId,
                request.locationCode.trim(),
                request.locationName.trim(),
                request.status == null ? 1 : request.status);
        return location(id);
    }

    @Transactional
    public Map<String, Object> updateLocation(
            Long id,
            ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        requireLocation(id);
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
                request.locationCode.trim(),
                id);
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        warehouseMapper.updateLocation(
                id,
                request.warehouseId,
                request.locationCode.trim(),
                request.locationName.trim(),
                request.status == null ? 1 : request.status);
        return location(id);
    }

    public List<Map<String, Object>> freezes() {
        return warehouseMapper.freezes();
    }

    @Transactional
    public Map<String, Object> freeze(ErpDtos.WarehouseFreezeRequest request, CurrentUser user) {
        Map<String, Object> stock = lockedStock(request.stockId);
        BigDecimal quantity = decimal(request.quantity);
        BigDecimal available = decimal(stock.get("quantity"))
                .subtract(decimal(stock.get("lockedQuantity")));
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
                number(stock.get("materialId")),
                number(stock.get("warehouseId")),
                number(stock.get("locationId")),
                text(stock.get("batchNo")),
                request.freezeType,
                quantity,
                request.sourceNo,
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
        return row(freezes(), "id", id, "冻结记录保存失败");
    }

    @Transactional
    public Map<String, Object> unfreeze(
            Long freezeId,
            ErpDtos.WarehouseUnfreezeRequest request,
            CurrentUser user) {
        Map<String, Object> freeze = warehouseMapper.lockedFreeze(freezeId);
        if (freeze == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "冻结记录不存在");
        }
        if (!"ACTIVE".equals(freeze.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "该冻结记录已经全部解冻");
        }
        BigDecimal quantity = decimal(request.quantity);
        BigDecimal remaining = decimal(freeze.get("quantity"));
        if (quantity.compareTo(remaining) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "解冻数量不能超过当前冻结数量");
        }
        Long stockId = number(freeze.get("stockId"));
        Map<String, Object> stock = lockedStock(stockId);
        BigDecimal lockedQuantity = decimal(stock.get("lockedQuantity"));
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
        return row(freezes(), "id", freezeId, "冻结记录不存在");
    }

    public List<Map<String, Object>> transfers() {
        return warehouseMapper.transfers();
    }

    @Transactional
    public Map<String, Object> createTransfer(
            ErpDtos.WarehouseTransferRequest request,
            CurrentUser user) {
        requireWarehouse(request.fromWarehouseId);
        requireWarehouse(request.toWarehouseId);
        BigDecimal total = BigDecimal.ZERO;
        List<TransferLine> lines = new ArrayList<>();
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
            lines.add(new TransferLine(
                    item.materialId,
                    fromLocationId,
                    toLocationId,
                    batchNo,
                    quantity,
                    unitCost,
                    item.remark,
                    lineNo));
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
        for (TransferLine line : lines) {
            warehouseMapper.insertTransferItem(
                    id,
                    line.lineNo,
                    line.materialId,
                    line.fromLocationId,
                    line.toLocationId,
                    line.batchNo,
                    line.quantity,
                    line.unitCost,
                    line.remark);
        }
        return row(transfers(), "id", id, "调拨单保存失败");
    }

    @Transactional
    public Map<String, Object> postTransfer(Long id, CurrentUser user) {
        Map<String, Object> transfer = lockedTransfer(id);
        if (!"DRAFT".equals(transfer.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调拨单可以过账");
        }
        Long fromWarehouseId = number(transfer.get("fromWarehouseId"));
        Long toWarehouseId = number(transfer.get("toWarehouseId"));
        String transferNo = String.valueOf(transfer.get("transferNo"));
        List<Map<String, Object>> items = transferItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "调拨单没有明细");
        }
        for (Map<String, Object> item : items) {
            Long materialId = number(item.get("materialId"));
            Long fromLocationId = number(item.get("fromLocationId"));
            Long toLocationId = number(item.get("toLocationId"));
            String batchNo = text(item.get("batchNo"));
            BigDecimal quantity = decimal(item.get("quantity"));
            BigDecimal available = stockAvailable(
                    materialId, fromWarehouseId, fromLocationId, batchNo);
            if (available.compareTo(quantity) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "调出库存不足：" + item.get("materialCode"));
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
        return row(transfers(), "id", id, "调拨单不存在");
    }

    @Transactional
    public Map<String, Object> reverseTransfer(
            Long id,
            ErpDtos.WarehouseTransferReverseRequest request,
            CurrentUser user) {
        Map<String, Object> transfer = lockedTransfer(id);
        if (!"POSTED".equals(transfer.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账调拨单可以冲销");
        }
        Long fromWarehouseId = number(transfer.get("fromWarehouseId"));
        Long toWarehouseId = number(transfer.get("toWarehouseId"));
        String transferNo = String.valueOf(transfer.get("transferNo"));
        List<Map<String, Object>> items = transferItems(id);
        for (Map<String, Object> item : items) {
            Long materialId = number(item.get("materialId"));
            Long fromLocationId = number(item.get("fromLocationId"));
            Long toLocationId = number(item.get("toLocationId"));
            String batchNo = text(item.get("batchNo"));
            BigDecimal quantity = decimal(item.get("quantity"));
            BigDecimal available = stockAvailable(
                    materialId, toWarehouseId, toLocationId, batchNo);
            if (available.compareTo(quantity) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "调入仓库可用库存不足，不能冲销：" + item.get("materialCode"));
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
        return row(transfers(), "id", id, "调拨单不存在");
    }

    public List<Map<String, Object>> checks() {
        return warehouseMapper.checks();
    }

    public Map<String, Object> checkDetail(Long id) {
        Map<String, Object> result = new LinkedHashMap<>(row(checks(), "id", id, "盘点单不存在"));
        result.put("items", warehouseMapper.checkItems(id));
        return result;
    }

    @Transactional
    public Map<String, Object> createCheck(
            ErpDtos.WarehouseCheckRequest request,
            CurrentUser user) {
        requireWarehouse(request.warehouseId);
        Long locationId = safeLocationId(request.locationId);
        validateLocation(request.warehouseId, locationId);
        List<Map<String, Object>> stocks =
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
        for (Map<String, Object> stock : stocks) {
            warehouseMapper.insertCheckItem(
                    id,
                    number(stock.get("id")),
                    lineNo,
                    number(stock.get("materialId")),
                    number(stock.get("warehouseId")),
                    number(stock.get("locationId")),
                    text(stock.get("batchNo")),
                    decimal(stock.get("quantity")));
            lineNo += 10;
        }
        return checkDetail(id);
    }

    @Transactional
    public Map<String, Object> saveCheck(
            Long id,
            ErpDtos.WarehouseCheckSaveRequest request,
            CurrentUser user) {
        Map<String, Object> check = lockedCheck(id);
        if (!"DRAFT".equals(check.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿盘点单可以录入");
        }
        for (ErpDtos.WarehouseCheckItemRequest item : request.items) {
            List<Map<String, Object>> items =
                    warehouseMapper.checkItemForUpdate(item.id, id);
            if (items.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "盘点明细不存在");
            }
            BigDecimal actual = decimal(item.actualQuantity);
            BigDecimal difference = actual.subtract(decimal(items.get(0).get("bookQuantity")));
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
    public Map<String, Object> postCheck(Long id, CurrentUser user) {
        Map<String, Object> check = lockedCheck(id);
        if (!"SUBMITTED".equals(check.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已提交的盘点单可以审核");
        }
        List<Map<String, Object>> items = warehouseMapper.postCheckItems(id);
        String adjustNo = ErpSupport.documentNo("ADJ");
        Long adjustId = warehouseMapper.insertAdjustmentFromCheck(
                adjustNo,
                id,
                "盘点单 " + check.get("checkNo") + " 自动生成",
                user.userId);
        BigDecimal totalAdjustment = BigDecimal.ZERO;
        int lineNo = 10;
        for (Map<String, Object> item : items) {
            Long stockId = number(item.get("stockId"));
            Map<String, Object> stock = lockedStock(stockId);
            BigDecimal currentQuantity = decimal(stock.get("quantity"));
            BigDecimal bookQuantity = decimal(item.get("bookQuantity"));
            if (currentQuantity.compareTo(bookQuantity) != 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "盘点期间库存已发生变化，请重新创建盘点单：" + item.get("materialId"));
            }
            BigDecimal actualQuantity = decimal(item.get("actualQuantity"));
            BigDecimal difference = actualQuantity.subtract(bookQuantity);
            if (difference.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            BigDecimal unitCost = decimal(stock.get("unitCost"));
            inventoryService.changeStockExact(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    text(item.get("batchNo")),
                    difference,
                    unitCost,
                    difference.compareTo(BigDecimal.ZERO) > 0 ? "CHECK_SURPLUS" : "CHECK_SHORTAGE",
                    String.valueOf(check.get("checkNo")),
                    id,
                    user.userId,
                    "库存盘点差异调整");
            warehouseMapper.insertAdjustmentItem(
                    adjustId,
                    lineNo,
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    text(item.get("batchNo")),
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
        Map<String, Object> check = lockedCheck(id);
        if (!"DRAFT".equals(check.get("status")) && !"SUBMITTED".equals(check.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前盘点单不能取消");
        }
        warehouseMapper.cancelCheck(id);
    }

    public List<Map<String, Object>> otherIo() {
        return warehouseMapper.otherIo();
    }

    @Transactional
    public Map<String, Object> createOtherIo(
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
        return row(otherIo(), "id", id, "其他出入库单保存失败");
    }

    @Transactional
    public Map<String, Object> postOtherIo(Long id, CurrentUser user) {
        Map<String, Object> document = lockedOtherIo(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿单据可以审核");
        }
        String ioType = String.valueOf(document.get("ioType"));
        String ioNo = String.valueOf(document.get("ioNo"));
        BigDecimal direction = isInbound(ioType) ? BigDecimal.ONE : BigDecimal.ONE.negate();
        List<Map<String, Object>> items = warehouseMapper.otherIoItems(id);
        for (Map<String, Object> item : items) {
            BigDecimal quantity = decimal(item.get("quantity")).multiply(direction);
            BigDecimal unitCost = decimal(item.get("unitCost"));
            if (unitCost.compareTo(BigDecimal.ZERO) == 0) {
                unitCost = currentCost(
                        number(item.get("materialId")),
                        number(item.get("warehouseId")),
                        number(item.get("locationId")),
                        text(item.get("batchNo")));
            }
            inventoryService.changeStock(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    text(item.get("batchNo")),
                    quantity,
                    unitCost,
                    ioType,
                    ioNo,
                    id,
                    user.userId,
                    ioTypeLabel(ioType));
        }
        warehouseMapper.postOtherIo(id, user.userId);
        return row(otherIo(), "id", id, "其他出入库单不存在");
    }

    @Transactional
    public void cancelOtherIo(Long id) {
        Map<String, Object> document = lockedOtherIo(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿单据可以作废");
        }
        warehouseMapper.cancelOtherIo(id);
    }

    public List<Map<String, Object>> adjustments() {
        return warehouseMapper.adjustments();
    }

    @Transactional
    public Map<String, Object> createAdjustment(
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
        return row(adjustments(), "id", id, "库存调整单保存失败");
    }

    @Transactional
    public Map<String, Object> postAdjustment(Long id, CurrentUser user) {
        Map<String, Object> document = lockedAdjustment(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调整单可以确认");
        }
        String adjustNo = String.valueOf(document.get("adjustNo"));
        List<Map<String, Object>> items = warehouseMapper.adjustmentItems(id);
        for (Map<String, Object> item : items) {
            BigDecimal quantity = decimal(item.get("quantity"));
            BigDecimal unitCost = decimal(item.get("unitCost"));
            if (unitCost.compareTo(BigDecimal.ZERO) == 0) {
                unitCost = currentCost(
                        number(item.get("materialId")),
                        number(item.get("warehouseId")),
                        number(item.get("locationId")),
                        text(item.get("batchNo")));
            }
            inventoryService.changeStockExact(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    text(item.get("batchNo")),
                    quantity,
                    unitCost,
                    quantity.compareTo(BigDecimal.ZERO) > 0 ? "ADJUSTMENT_IN" : "ADJUSTMENT_OUT",
                    adjustNo,
                    id,
                    user.userId,
                    "手工库存调整");
        }
        warehouseMapper.updateAdjustmentPosted(id, user.userId);
        return row(adjustments(), "id", id, "库存调整单不存在");
    }

    @Transactional
    public void cancelAdjustment(Long id) {
        Map<String, Object> document = lockedAdjustment(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调整单可以作废");
        }
        warehouseMapper.cancelAdjustment(id);
    }

    private Map<String, Object> lockedStock(Long stockId) {
        Map<String, Object> stock = warehouseMapper.lockedStock(stockId);
        if (stock == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存余额不存在");
        }
        return stock;
    }

    private Map<String, Object> lockedTransfer(Long id) {
        Map<String, Object> transfer = warehouseMapper.lockedTransfer(id);
        if (transfer == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "调拨单不存在");
        }
        return transfer;
    }

    private List<Map<String, Object>> transferItems(Long transferId) {
        return warehouseMapper.transferItems(transferId);
    }

    private Map<String, Object> lockedCheck(Long id) {
        Map<String, Object> check = warehouseMapper.lockedCheck(id);
        if (check == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "盘点单不存在");
        }
        return check;
    }

    private Map<String, Object> lockedOtherIo(Long id) {
        Map<String, Object> document = warehouseMapper.lockedOtherIo(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "其他出入库单不存在");
        }
        return document;
    }

    private Map<String, Object> lockedAdjustment(Long id) {
        Map<String, Object> document = warehouseMapper.lockedAdjustment(id);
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
        BigDecimal value = warehouseMapper.stockAvailable(
                materialId,
                warehouseId,
                locationId,
                batchNo);
        return decimal(value);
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
        BigDecimal standardCost = warehouseMapper.materialStandardCost(materialId);
        return decimal(standardCost);
    }

    private void writeAuditLog(
            Map<String, Object> stock,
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
                number(stock.get("materialId")),
                number(stock.get("warehouseId")),
                number(stock.get("locationId")),
                text(stock.get("batchNo")),
                quantityChange,
                decimal(stock.get("quantity")),
                decimal(stock.get("unitCost")),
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
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("REWORK_IN", "返工入库");
        labels.put("SCRAP_OUT", "报废出库");
        labels.put("SAMPLE_OUT", "样品出库");
        labels.put("OTHER_IN", "其他入库");
        labels.put("OTHER_OUT", "其他出库");
        return labels.containsKey(ioType) ? labels.get(ioType) : ioType;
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

    private Map<String, Object> row(
            List<Map<String, Object>> rows,
            String key,
            Long id,
            String message) {
        for (Map<String, Object> row : rows) {
            if (number(row.get(key)) == id.longValue()) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private Map<String, Object> location(Long id) {
        return row(locations(), "id", id, "库位不存在");
    }

    private void requireLocation(Long id) {
        Integer count = warehouseMapper.countLocationById(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库位不存在");
        }
    }

    private Long number(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private Long safeLocationId(Long value) {
        return value == null ? 0L : value;
    }

    private BigDecimal decimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal
                ? (BigDecimal) value
                : new BigDecimal(String.valueOf(value));
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static class TransferLine {
        private final Long materialId;
        private final Long fromLocationId;
        private final Long toLocationId;
        private final String batchNo;
        private final BigDecimal quantity;
        private final BigDecimal unitCost;
        private final String remark;
        private final int lineNo;

        private TransferLine(
                Long materialId,
                Long fromLocationId,
                Long toLocationId,
                String batchNo,
                BigDecimal quantity,
                BigDecimal unitCost,
                String remark,
                int lineNo) {
            this.materialId = materialId;
            this.fromLocationId = fromLocationId;
            this.toLocationId = toLocationId;
            this.batchNo = batchNo;
            this.quantity = quantity;
            this.unitCost = unitCost;
            this.remark = remark;
            this.lineNo = lineNo;
        }
    }
}
