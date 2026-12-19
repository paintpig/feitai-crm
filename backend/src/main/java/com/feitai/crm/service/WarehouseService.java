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
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class WarehouseService {

    private static final List<String> OTHER_IO_TYPES = Arrays.asList(
            "REWORK_IN", "SCRAP_OUT", "SAMPLE_OUT", "OTHER_IN", "OTHER_OUT");

    private final JdbcTemplate jdbc;
    private final InventoryService inventoryService;

    public WarehouseService(JdbcTemplate jdbc, InventoryService inventoryService) {
        this.jdbc = jdbc;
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
        result.put("activeFreezeCount", count("SELECT COUNT(*) FROM wh_stock_freeze WHERE status = 'ACTIVE'"));
        result.put("draftTransferCount", count(
                "SELECT COUNT(*) FROM wh_transfer_main WHERE status = 'DRAFT'"));
        result.put("pendingCheckCount", count(
                "SELECT COUNT(*) FROM wh_check_main WHERE status IN ('DRAFT','SUBMITTED')"));
        result.put("draftOtherIoCount", count(
                "SELECT COUNT(*) FROM wh_other_io_main WHERE status = 'DRAFT'"));
        result.put("draftAdjustmentCount", count(
                "SELECT COUNT(*) FROM wh_adjust_main WHERE status = 'DRAFT'"));
        return result;
    }

    public List<Map<String, Object>> balances() {
        return inventoryService.list();
    }

    public List<Map<String, Object>> locations() {
        return jdbc.queryForList(
                "SELECT id, warehouse_id AS warehouseId, location_code AS locationCode, " +
                        "location_name AS locationName, status FROM erp_location " +
                        "ORDER BY warehouse_id, location_code");
    }

    @Transactional
    public Map<String, Object> createLocation(ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        Integer duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_location WHERE warehouse_id = ? AND location_code = ?",
                Integer.class,
                request.warehouseId,
                request.locationCode.trim());
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        jdbc.update(
                "INSERT INTO erp_location " +
                        "(warehouse_id, location_code, location_name, status) VALUES (?, ?, ?, ?)",
                request.warehouseId,
                request.locationCode.trim(),
                request.locationName.trim(),
                request.status == null ? 1 : request.status);
        Long id = idOf(
                "SELECT id FROM erp_location WHERE warehouse_id = ? AND location_code = ?",
                new Object[] {request.warehouseId, request.locationCode.trim()});
        return location(id);
    }

    @Transactional
    public Map<String, Object> updateLocation(
            Long id,
            ErpDtos.WarehouseLocationRequest request) {
        requireWarehouse(request.warehouseId);
        requireLocation(id);
        Long currentWarehouseId = jdbc.queryForObject(
                "SELECT warehouse_id FROM erp_location WHERE id = ?",
                Long.class,
                id);
        if (!request.warehouseId.equals(currentWarehouseId)) {
            Integer stockCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM inv_stock WHERE location_id = ?",
                    Integer.class,
                    id);
            if (stockCount != null && stockCount > 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "该库位已有库存记录，不能直接变更所属仓库");
            }
        }
        Integer duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_location " +
                        "WHERE warehouse_id = ? AND location_code = ? AND id <> ?",
                Integer.class,
                request.warehouseId,
                request.locationCode.trim(),
                id);
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一仓库下的库位编码不能重复");
        }
        jdbc.update(
                "UPDATE erp_location SET warehouse_id = ?, location_code = ?, " +
                        "location_name = ?, status = ? WHERE id = ?",
                request.warehouseId,
                request.locationCode.trim(),
                request.locationName.trim(),
                request.status == null ? 1 : request.status,
                id);
        return location(id);
    }

    public List<Map<String, Object>> freezes() {
        return jdbc.queryForList(
                "SELECT f.id, f.freeze_no AS freezeNo, f.stock_id AS stockId, f.freeze_type AS freezeType, " +
                        "f.initial_quantity AS initialQuantity, f.quantity, f.status, f.source_no AS sourceNo, " +
                        "f.remark, f.created_at AS createdAt, f.released_at AS releasedAt, " +
                        "f.material_id AS materialId, m.material_code AS materialCode, " +
                        "m.material_name AS materialName, f.warehouse_id AS warehouseId, " +
                        "w.warehouse_name AS warehouseName, f.location_id AS locationId, " +
                        "COALESCE(l.location_name, '默认库位') AS locationName, f.batch_no AS batchNo, " +
                        "s.quantity AS stockQuantity, s.locked_quantity AS lockedQuantity, " +
                        "(s.quantity - s.locked_quantity) AS availableQuantity, " +
                        "u.username AS createdByName " +
                        "FROM wh_stock_freeze f JOIN erp_material m ON m.id = f.material_id " +
                        "JOIN erp_warehouse w ON w.id = f.warehouse_id " +
                        "LEFT JOIN erp_location l ON l.id = f.location_id " +
                        "LEFT JOIN sys_user u ON u.id = f.created_by " +
                        "JOIN inv_stock s ON s.id = f.stock_id ORDER BY f.id DESC");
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
        jdbc.update(
                "UPDATE inv_stock SET locked_quantity = locked_quantity + ? WHERE id = ?",
                quantity,
                request.stockId);
        jdbc.update(
                "INSERT INTO wh_stock_freeze " +
                        "(freeze_no, stock_id, material_id, warehouse_id, location_id, batch_no, " +
                        "freeze_type, initial_quantity, quantity, status, source_no, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?)",
                freezeNo,
                request.stockId,
                number(stock.get("materialId")),
                number(stock.get("warehouseId")),
                number(stock.get("locationId")),
                text(stock.get("batchNo")),
                request.freezeType,
                quantity,
                quantity,
                request.sourceNo,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM wh_stock_freeze WHERE freeze_no = ?", freezeNo);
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
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, stock_id AS stockId, quantity, status, freeze_type AS freezeType " +
                        "FROM wh_stock_freeze WHERE id = ? FOR UPDATE",
                freezeId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "冻结记录不存在");
        }
        Map<String, Object> freeze = rows.get(0);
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
        jdbc.update(
                "UPDATE inv_stock SET locked_quantity = locked_quantity - ? WHERE id = ?",
                quantity,
                stockId);
        jdbc.update(
                "UPDATE wh_stock_freeze SET quantity = ?, status = ?, released_at = ?, released_by = ? " +
                        "WHERE id = ?",
                newRemaining,
                newRemaining.compareTo(BigDecimal.ZERO) == 0 ? "RELEASED" : "ACTIVE",
                newRemaining.compareTo(BigDecimal.ZERO) == 0
                        ? new java.sql.Timestamp(System.currentTimeMillis())
                        : null,
                newRemaining.compareTo(BigDecimal.ZERO) == 0 ? user.userId : null,
                freezeId);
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
        return jdbc.queryForList(
                "SELECT m.id, m.transfer_no AS transferNo, m.transfer_date AS transferDate, " +
                        "m.from_warehouse_id AS fromWarehouseId, fw.warehouse_name AS fromWarehouseName, " +
                        "m.to_warehouse_id AS toWarehouseId, tw.warehouse_name AS toWarehouseName, " +
                        "m.status, m.total_quantity AS totalQuantity, m.remark, " +
                        "m.created_at AS createdAt, m.posted_at AS postedAt, m.reversed_at AS reversedAt, " +
                        "m.reversal_reason AS reversalReason, " +
                        "(SELECT COUNT(*) FROM wh_transfer_item i WHERE i.transfer_id = m.id) AS itemCount " +
                        "FROM wh_transfer_main m JOIN erp_warehouse fw ON fw.id = m.from_warehouse_id " +
                        "JOIN erp_warehouse tw ON tw.id = m.to_warehouse_id ORDER BY m.id DESC");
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
        jdbc.update(
                "INSERT INTO wh_transfer_main " +
                        "(transfer_no, transfer_date, from_warehouse_id, to_warehouse_id, status, " +
                        "total_quantity, remark, created_by) VALUES (?, ?, ?, ?, 'DRAFT', ?, ?, ?)",
                transferNo,
                ErpSupport.dateOrToday(request.transferDate),
                request.fromWarehouseId,
                request.toWarehouseId,
                total,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM wh_transfer_main WHERE transfer_no = ?", transferNo);
        for (TransferLine line : lines) {
            jdbc.update(
                    "INSERT INTO wh_transfer_item " +
                            "(transfer_id, line_no, material_id, from_location_id, to_location_id, " +
                            "batch_no, quantity, unit_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        jdbc.update(
                "UPDATE wh_transfer_main SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                user.userId,
                id);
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
        jdbc.update(
                "UPDATE wh_transfer_main SET status = 'REVERSED', reversed_by = ?, " +
                        "reversed_at = CURRENT_TIMESTAMP(3), reversal_reason = ? WHERE id = ?",
                user.userId,
                StringUtils.hasText(request.reason)
                        ? request.reason.trim()
                        : "调拨单冲销",
                id);
        return row(transfers(), "id", id, "调拨单不存在");
    }

    public List<Map<String, Object>> checks() {
        return jdbc.queryForList(
                "SELECT c.id, c.check_no AS checkNo, c.check_date AS checkDate, " +
                        "c.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "c.location_id AS locationId, COALESCE(l.location_name, '全部库位') AS locationName, " +
                        "c.status, c.total_actual AS totalActual, c.total_difference AS totalDifference, " +
                        "c.remark, c.created_at AS createdAt, c.submitted_at AS submittedAt, " +
                        "c.posted_at AS postedAt, " +
                        "(SELECT COUNT(*) FROM wh_check_item i WHERE i.check_id = c.id) AS itemCount " +
                        "FROM wh_check_main c JOIN erp_warehouse w ON w.id = c.warehouse_id " +
                        "LEFT JOIN erp_location l ON l.id = c.location_id ORDER BY c.id DESC");
    }

    public Map<String, Object> checkDetail(Long id) {
        Map<String, Object> result = new LinkedHashMap<>(row(checks(), "id", id, "盘点单不存在"));
        result.put("items", jdbc.queryForList(
                "SELECT i.id, i.stock_id AS stockId, i.line_no AS lineNo, i.material_id AS materialId, " +
                        "m.material_code AS materialCode, m.material_name AS materialName, " +
                        "m.unit_code AS unitCode, m.specification, i.location_id AS locationId, " +
                        "COALESCE(l.location_name, '默认库位') AS locationName, i.batch_no AS batchNo, " +
                        "i.book_quantity AS bookQuantity, i.actual_quantity AS actualQuantity, " +
                        "i.difference_quantity AS differenceQuantity, i.result_type AS resultType, " +
                        "i.remark FROM wh_check_item i JOIN erp_material m ON m.id = i.material_id " +
                        "LEFT JOIN erp_location l ON l.id = i.location_id " +
                        "WHERE i.check_id = ? ORDER BY i.line_no",
                id));
        return result;
    }

    @Transactional
    public Map<String, Object> createCheck(
            ErpDtos.WarehouseCheckRequest request,
            CurrentUser user) {
        requireWarehouse(request.warehouseId);
        Long locationId = safeLocationId(request.locationId);
        validateLocation(request.warehouseId, locationId);
        List<Map<String, Object>> stocks = jdbc.queryForList(
                "SELECT id, material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, quantity " +
                        "FROM inv_stock WHERE warehouse_id = ? AND quantity <> 0 " +
                        (locationId == 0 ? "" : "AND location_id = ? ") +
                        "ORDER BY material_id, location_id, batch_no, id",
                locationId == 0
                        ? new Object[] {request.warehouseId}
                        : new Object[] {request.warehouseId, locationId});
        if (stocks.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "所选范围内没有可盘点的库存");
        }
        String checkNo = ErpSupport.documentNo("CK");
        jdbc.update(
                "INSERT INTO wh_check_main " +
                        "(check_no, check_date, warehouse_id, location_id, status, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, 'DRAFT', ?, ?)",
                checkNo,
                ErpSupport.dateOrToday(request.checkDate),
                request.warehouseId,
                locationId,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM wh_check_main WHERE check_no = ?", checkNo);
        int lineNo = 10;
        for (Map<String, Object> stock : stocks) {
            jdbc.update(
                    "INSERT INTO wh_check_item " +
                            "(check_id, stock_id, line_no, material_id, warehouse_id, location_id, " +
                            "batch_no, book_quantity) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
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
            List<Map<String, Object>> items = jdbc.queryForList(
                    "SELECT book_quantity AS bookQuantity FROM wh_check_item " +
                            "WHERE id = ? AND check_id = ? FOR UPDATE",
                    item.id,
                    id);
            if (items.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "盘点明细不存在");
            }
            BigDecimal actual = decimal(item.actualQuantity);
            BigDecimal difference = actual.subtract(decimal(items.get(0).get("bookQuantity")));
            jdbc.update(
                    "UPDATE wh_check_item SET actual_quantity = ?, difference_quantity = ?, " +
                            "result_type = ?, remark = ? WHERE id = ?",
                    actual,
                    difference,
                    differenceResult(difference),
                    item.remark,
                    item.id);
        }
        BigDecimal totalActual = jdbc.queryForObject(
                "SELECT COALESCE(SUM(actual_quantity), 0) FROM wh_check_item WHERE check_id = ?",
                BigDecimal.class,
                id);
        BigDecimal totalDifference = jdbc.queryForObject(
                "SELECT COALESCE(SUM(difference_quantity), 0) FROM wh_check_item WHERE check_id = ?",
                BigDecimal.class,
                id);
        boolean submit = Boolean.TRUE.equals(request.submit);
        if (submit) {
            Integer unrecorded = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM wh_check_item WHERE check_id = ? AND actual_quantity IS NULL",
                    Integer.class,
                    id);
            if (unrecorded != null && unrecorded > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "仍有盘点明细未录入实盘数量");
            }
        }
        jdbc.update(
                "UPDATE wh_check_main SET total_actual = ?, total_difference = ?, status = ?, " +
                        "submitted_by = ?, submitted_at = ? WHERE id = ?",
                decimal(totalActual),
                decimal(totalDifference),
                submit ? "SUBMITTED" : "DRAFT",
                submit ? user.userId : null,
                submit ? new java.sql.Timestamp(System.currentTimeMillis()) : null,
                id);
        return checkDetail(id);
    }

    @Transactional
    public Map<String, Object> postCheck(Long id, CurrentUser user) {
        Map<String, Object> check = lockedCheck(id);
        if (!"SUBMITTED".equals(check.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已提交的盘点单可以审核");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, stock_id AS stockId, material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, book_quantity AS bookQuantity, " +
                        "actual_quantity AS actualQuantity, difference_quantity AS differenceQuantity " +
                        "FROM wh_check_item WHERE check_id = ? ORDER BY line_no, id",
                id);
        String adjustNo = ErpSupport.documentNo("ADJ");
        jdbc.update(
                "INSERT INTO wh_adjust_main " +
                        "(adjust_no, adjust_date, source_check_id, status, remark, created_by) " +
                        "VALUES (?, CURRENT_DATE, ?, 'DRAFT', ?, ?)",
                adjustNo,
                id,
                "盘点单 " + check.get("checkNo") + " 自动生成",
                user.userId);
        Long adjustId = idOf("SELECT id FROM wh_adjust_main WHERE adjust_no = ?", adjustNo);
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
            jdbc.update(
                    "INSERT INTO wh_adjust_item " +
                            "(adjust_id, line_no, material_id, warehouse_id, location_id, batch_no, " +
                            "quantity, unit_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        jdbc.update(
                "UPDATE wh_adjust_main SET status = 'POSTED', total_quantity = ?, " +
                        "posted_by = ?, posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                totalAdjustment,
                user.userId,
                adjustId);
        jdbc.update(
                "UPDATE wh_check_main SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                user.userId,
                id);
        return checkDetail(id);
    }

    @Transactional
    public void cancelCheck(Long id) {
        Map<String, Object> check = lockedCheck(id);
        if (!"DRAFT".equals(check.get("status")) && !"SUBMITTED".equals(check.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前盘点单不能取消");
        }
        jdbc.update("UPDATE wh_check_main SET status = 'CANCELLED' WHERE id = ?", id);
    }

    public List<Map<String, Object>> otherIo() {
        return jdbc.queryForList(
                "SELECT m.id, m.io_no AS ioNo, m.io_type AS ioType, m.business_date AS businessDate, " +
                        "m.source_no AS sourceNo, m.status, m.total_quantity AS totalQuantity, m.remark, " +
                        "m.created_at AS createdAt, m.posted_at AS postedAt, " +
                        "(SELECT COUNT(*) FROM wh_other_io_item i WHERE i.io_id = m.id) AS itemCount " +
                        "FROM wh_other_io_main m ORDER BY m.id DESC");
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
        jdbc.update(
                "INSERT INTO wh_other_io_main " +
                        "(io_no, io_type, business_date, source_no, status, total_quantity, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, 'DRAFT', ?, ?, ?)",
                ioNo,
                request.ioType,
                ErpSupport.dateOrToday(request.businessDate),
                request.sourceNo,
                total,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM wh_other_io_main WHERE io_no = ?", ioNo);
        for (ErpDtos.WarehouseOtherIoItemRequest item : request.items) {
            jdbc.update(
                    "INSERT INTO wh_other_io_item " +
                            "(io_id, line_no, material_id, warehouse_id, location_id, batch_no, " +
                            "quantity, unit_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, quantity, unit_cost AS unitCost " +
                        "FROM wh_other_io_item WHERE io_id = ? ORDER BY line_no",
                id);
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
        jdbc.update(
                "UPDATE wh_other_io_main SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                user.userId,
                id);
        return row(otherIo(), "id", id, "其他出入库单不存在");
    }

    @Transactional
    public void cancelOtherIo(Long id) {
        Map<String, Object> document = lockedOtherIo(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿单据可以作废");
        }
        jdbc.update("UPDATE wh_other_io_main SET status = 'CANCELLED' WHERE id = ?", id);
    }

    public List<Map<String, Object>> adjustments() {
        return jdbc.queryForList(
                "SELECT a.id, a.adjust_no AS adjustNo, a.adjust_date AS adjustDate, " +
                        "a.source_check_id AS sourceCheckId, c.check_no AS sourceCheckNo, " +
                        "a.status, a.total_quantity AS totalQuantity, a.remark, a.created_at AS createdAt, " +
                        "a.posted_at AS postedAt, " +
                        "(SELECT COUNT(*) FROM wh_adjust_item i WHERE i.adjust_id = a.id) AS itemCount " +
                        "FROM wh_adjust_main a LEFT JOIN wh_check_main c ON c.id = a.source_check_id " +
                        "ORDER BY a.id DESC");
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
        jdbc.update(
                "INSERT INTO wh_adjust_main " +
                        "(adjust_no, adjust_date, status, total_quantity, remark, created_by) " +
                        "VALUES (?, ?, 'DRAFT', ?, ?, ?)",
                adjustNo,
                ErpSupport.dateOrToday(request.adjustDate),
                total,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM wh_adjust_main WHERE adjust_no = ?", adjustNo);
        for (ErpDtos.WarehouseAdjustItemRequest item : request.items) {
            jdbc.update(
                    "INSERT INTO wh_adjust_item " +
                            "(adjust_id, line_no, material_id, warehouse_id, location_id, batch_no, " +
                            "quantity, unit_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, quantity, unit_cost AS unitCost " +
                        "FROM wh_adjust_item WHERE adjust_id = ? ORDER BY line_no",
                id);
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
        jdbc.update(
                "UPDATE wh_adjust_main SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                user.userId,
                id);
        return row(adjustments(), "id", id, "库存调整单不存在");
    }

    @Transactional
    public void cancelAdjustment(Long id) {
        Map<String, Object> document = lockedAdjustment(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿调整单可以作废");
        }
        jdbc.update("UPDATE wh_adjust_main SET status = 'CANCELLED' WHERE id = ?", id);
    }

    private Map<String, Object> lockedStock(Long stockId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, quantity, " +
                        "locked_quantity AS lockedQuantity, unit_cost AS unitCost " +
                        "FROM inv_stock WHERE id = ? FOR UPDATE",
                stockId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存余额不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockedTransfer(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, transfer_no AS transferNo, from_warehouse_id AS fromWarehouseId, " +
                        "to_warehouse_id AS toWarehouseId, status FROM wh_transfer_main " +
                        "WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "调拨单不存在");
        }
        return rows.get(0);
    }

    private List<Map<String, Object>> transferItems(Long transferId) {
        return jdbc.queryForList(
                "SELECT i.id, i.material_id AS materialId, m.material_code AS materialCode, " +
                        "i.from_location_id AS fromLocationId, i.to_location_id AS toLocationId, " +
                        "i.batch_no AS batchNo, i.quantity, i.unit_cost AS unitCost " +
                        "FROM wh_transfer_item i JOIN erp_material m ON m.id = i.material_id " +
                        "WHERE i.transfer_id = ? ORDER BY i.line_no, i.id",
                transferId);
    }

    private Map<String, Object> lockedCheck(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, check_no AS checkNo, status FROM wh_check_main WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "盘点单不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockedOtherIo(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, io_no AS ioNo, io_type AS ioType, status FROM wh_other_io_main " +
                        "WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "其他出入库单不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockedAdjustment(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, adjust_no AS adjustNo, status FROM wh_adjust_main " +
                        "WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "库存调整单不存在");
        }
        return rows.get(0);
    }

    private BigDecimal stockAvailable(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo) {
        List<BigDecimal> values = jdbc.query(
                "SELECT GREATEST(quantity - locked_quantity, 0) FROM inv_stock " +
                        "WHERE material_id = ? AND warehouse_id = ? AND location_id = ? AND batch_no = ?",
                (rs, rowNum) -> rs.getBigDecimal(1),
                materialId,
                warehouseId,
                locationId,
                batchNo);
        return values.isEmpty() ? BigDecimal.ZERO : decimal(values.get(0));
    }

    private BigDecimal currentCost(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo) {
        List<BigDecimal> values = jdbc.query(
                "SELECT unit_cost FROM inv_stock WHERE material_id = ? AND warehouse_id = ? " +
                        "AND location_id = ? AND batch_no = ?",
                (rs, rowNum) -> rs.getBigDecimal(1),
                materialId,
                warehouseId,
                locationId,
                batchNo);
        if (!values.isEmpty()) {
            return decimal(values.get(0));
        }
        BigDecimal standardCost = jdbc.queryForObject(
                "SELECT standard_cost FROM erp_material WHERE id = ?",
                BigDecimal.class,
                materialId);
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
        jdbc.update(
                "INSERT INTO inv_stock_log " +
                        "(biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no, " +
                        "quantity_change, balance_after, unit_cost, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_material WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料不存在或已停用");
        }
    }

    private void requireWarehouse(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_warehouse WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    private void validateLocation(Long warehouseId, Long locationId) {
        if (locationId == null || locationId == 0L) {
            return;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_location WHERE id = ? AND warehouse_id = ? AND status = 1",
                Integer.class,
                locationId,
                warehouseId);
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

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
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

    private long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }

    private long idOf(String sql, Object[] values) {
        Long id = jdbc.queryForObject(sql, Long.class, values);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }

    private Map<String, Object> location(Long id) {
        return row(locations(), "id", id, "库位不存在");
    }

    private void requireLocation(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_location WHERE id = ?",
                Integer.class,
                id);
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
