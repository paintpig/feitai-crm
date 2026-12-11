package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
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
public class ProductionService {

    private final JdbcTemplate jdbc;
    private final InventoryService inventoryService;
    private final ErpMasterService masterService;

    public ProductionService(
            JdbcTemplate jdbc,
            InventoryService inventoryService,
            ErpMasterService masterService) {
        this.jdbc = jdbc;
        this.inventoryService = inventoryService;
        this.masterService = masterService;
    }

    public List<Map<String, Object>> workOrders() {
        return jdbc.queryForList(
                "SELECT w.id, w.work_order_no AS workOrderNo, w.product_id AS productId, " +
                        "m.material_code AS productCode, m.material_name AS productName, " +
                        "w.bom_id AS bomId, b.bom_code AS bomCode, w.planned_quantity AS plannedQuantity, " +
                        "w.completed_quantity AS completedQuantity, w.start_date AS startDate, " +
                        "w.due_date AS dueDate, w.priority, w.status, w.default_warehouse_id AS warehouseId, " +
                        "wh.warehouse_name AS warehouseName, w.remark, w.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM mo_bom_snapshot s WHERE s.work_order_id = w.id) AS materialCount, " +
                        "(SELECT COUNT(*) FROM mo_bom_snapshot s WHERE s.work_order_id = w.id " +
                        " AND s.issued_quantity < s.required_quantity) AS shortageMaterialCount " +
                        "FROM mo_work_order w JOIN erp_material m ON m.id = w.product_id " +
                        "JOIN erp_bom b ON b.id = w.bom_id " +
                        "JOIN erp_warehouse wh ON wh.id = w.default_warehouse_id " +
                        "ORDER BY w.id DESC");
    }

    public Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("draft", countStatus("DRAFT"));
        result.put("released", countStatus("RELEASED"));
        result.put("inProgress", countStatus("IN_PROGRESS"));
        result.put("completed", countStatus("COMPLETED"));
        result.put("workOrders", workOrders());
        return result;
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> result = new LinkedHashMap<>(
                row(workOrders(), "id", id, "生产工单不存在"));
        result.put("materials", jdbc.queryForList(
                "SELECT s.id, s.material_id AS materialId, m.material_code AS materialCode, " +
                        "m.material_name AS materialName, m.unit_code AS unitCode, " +
                        "s.required_quantity AS requiredQuantity, s.issued_quantity AS issuedQuantity, " +
                        "(s.required_quantity - s.issued_quantity) AS remainingQuantity, s.unit_cost AS unitCost " +
                        "FROM mo_bom_snapshot s JOIN erp_material m ON m.id = s.material_id " +
                        "WHERE s.work_order_id = ? ORDER BY m.material_code",
                id));
        result.put("reports", jdbc.queryForList(
                "SELECT id, process_name AS processName, report_date AS reportDate, " +
                        "good_quantity AS goodQuantity, defect_quantity AS defectQuantity, remark " +
                        "FROM mo_process_report WHERE work_order_id = ? ORDER BY id DESC",
                id));
        return result;
    }

    @Transactional
    public Map<String, Object> create(ErpDtos.WorkOrderRequest request, CurrentUser user) {
        requireProduct(request.productId);
        Long bomId = request.bomId == null ? masterService.findActiveBom(request.productId) : request.bomId;
        List<Map<String, Object>> bomRows = jdbc.queryForList(
                "SELECT id FROM erp_bom WHERE id = ? AND product_id = ? AND status = 'ACTIVE' AND deleted = 0",
                bomId,
                request.productId);
        if (bomRows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BOM与产品不匹配或未启用");
        }
        Long warehouseId = request.warehouseId == null
                ? masterService.defaultWarehouseId()
                : request.warehouseId;
        requireWarehouse(warehouseId);
        String documentNo = ErpSupport.documentNo("MO");
        jdbc.update(
                "INSERT INTO mo_work_order " +
                        "(work_order_no, product_id, bom_id, planned_quantity, completed_quantity, " +
                        "start_date, due_date, priority, status, default_warehouse_id, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, 0, ?, ?, ?, 'DRAFT', ?, ?, ?)",
                documentNo,
                request.productId,
                bomId,
                request.plannedQuantity,
                request.startDate == null ? null : ErpSupport.parseDate(request.startDate),
                request.dueDate == null ? null : ErpSupport.parseDate(request.dueDate),
                StringUtils.hasText(request.priority) ? request.priority : "NORMAL",
                warehouseId,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM mo_work_order WHERE work_order_no = ?", documentNo);
        List<Map<String, Object>> bomItems = jdbc.queryForList(
                "SELECT i.material_id AS materialId, i.quantity, i.loss_rate AS lossRate, " +
                        "m.standard_cost AS standardCost " +
                        "FROM erp_bom_item i JOIN erp_material m ON m.id = i.material_id " +
                        "WHERE i.bom_id = ? ORDER BY i.sort_no, i.id",
                bomId);
        for (Map<String, Object> item : bomItems) {
            BigDecimal lossMultiplier = BigDecimal.ONE.add(
                    ((BigDecimal) item.get("lossRate")).divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            BigDecimal required = request.plannedQuantity
                    .multiply((BigDecimal) item.get("quantity"))
                    .multiply(lossMultiplier)
                    .setScale(4, RoundingMode.HALF_UP);
            jdbc.update(
                    "INSERT INTO mo_bom_snapshot " +
                            "(work_order_id, material_id, required_quantity, issued_quantity, unit_cost) " +
                            "VALUES (?, ?, ?, 0, ?)",
                    id,
                    ((Number) item.get("materialId")).longValue(),
                    required,
                    item.get("standardCost"));
        }
        return detail(id);
    }

    @Transactional
    public Map<String, Object> release(Long id) {
        Map<String, Object> order = lockedOrder(id);
        if (!"DRAFT".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿工单可以下达");
        }
        jdbc.update(
                "UPDATE mo_work_order SET status = 'RELEASED', " +
                        "start_date = COALESCE(start_date, CURRENT_DATE) WHERE id = ?",
                id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> issue(Long id, CurrentUser user) {
        Map<String, Object> order = lockedOrder(id);
        if (!"RELEASED".equals(order.get("status")) && !"IN_PROGRESS".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "工单下达后才能领料");
        }
        List<Map<String, Object>> materials = jdbc.queryForList(
                "SELECT id, material_id AS materialId, " +
                        "(required_quantity - issued_quantity) AS quantity, unit_cost AS unitCost " +
                        "FROM mo_bom_snapshot WHERE work_order_id = ? " +
                        "AND issued_quantity < required_quantity ORDER BY id",
                id);
        if (materials.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "工单物料已全部领用");
        }
        Long warehouseId = ((Number) order.get("warehouseId")).longValue();
        String issueNo = ErpSupport.documentNo("MI");
        jdbc.update(
                "INSERT INTO mo_issue " +
                        "(issue_no, work_order_id, issue_date, warehouse_id, status, remark, created_by) " +
                        "VALUES (?, ?, CURRENT_DATE, ?, 'POSTED', '按BOM快照自动领料', ?)",
                issueNo,
                id,
                warehouseId,
                user.userId);
        Long issueId = idOf("SELECT id FROM mo_issue WHERE issue_no = ?", issueNo);
        for (Map<String, Object> item : materials) {
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            Long materialId = ((Number) item.get("materialId")).longValue();
            inventoryService.changeStock(
                    materialId,
                    warehouseId,
                    0L,
                    "",
                    quantity.negate(),
                    (BigDecimal) item.get("unitCost"),
                    "MO_ISSUE",
                    issueNo,
                    issueId,
                    user.userId,
                    "生产工单领料");
            jdbc.update(
                    "INSERT INTO mo_issue_item " +
                            "(issue_id, snapshot_id, material_id, quantity) VALUES (?, ?, ?, ?)",
                    issueId,
                    ((Number) item.get("id")).longValue(),
                    materialId,
                    quantity);
            jdbc.update(
                    "UPDATE mo_bom_snapshot SET issued_quantity = issued_quantity + ? WHERE id = ?",
                    quantity,
                    ((Number) item.get("id")).longValue());
        }
        jdbc.update("UPDATE mo_work_order SET status = 'IN_PROGRESS' WHERE id = ?", id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> report(
            Long id,
            ErpDtos.ProductionActionRequest request,
            CurrentUser user) {
        Map<String, Object> order = lockedOrder(id);
        if (!"RELEASED".equals(order.get("status")) && !"IN_PROGRESS".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能报工");
        }
        BigDecimal good = ErpSupport.decimal(request.goodQuantity);
        BigDecimal defect = ErpSupport.decimal(request.defectQuantity);
        if (good.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "本次报工合格数量必须大于 0");
        }
        BigDecimal planned = (BigDecimal) order.get("plannedQuantity");
        BigDecimal completed = (BigDecimal) order.get("completedQuantity");
        BigDecimal reported = jdbc.queryForObject(
                "SELECT COALESCE(SUM(good_quantity), 0) FROM mo_process_report WHERE work_order_id = ?",
                BigDecimal.class,
                id);
        if (reported != null && reported.add(good).compareTo(planned) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "报工数量超过工单剩余可完工数量");
        }
        jdbc.update(
                "INSERT INTO mo_process_report " +
                        "(work_order_id, process_name, report_date, good_quantity, defect_quantity, " +
                        "operator_employee_id, remark, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id,
                StringUtils.hasText(request.processName) ? request.processName.trim() : "总装",
                request.actionDate == null ? new Date(System.currentTimeMillis())
                        : ErpSupport.parseDate(request.actionDate),
                good,
                defect,
                user.employeeId,
                request.remark,
                user.userId);
        jdbc.update("UPDATE mo_work_order SET status = 'IN_PROGRESS' WHERE id = ?", id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> finish(
            Long id,
            ErpDtos.ProductionActionRequest request,
            CurrentUser user) {
        Map<String, Object> order = lockedOrder(id);
        if (!"RELEASED".equals(order.get("status")) && !"IN_PROGRESS".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能完工入库");
        }
        BigDecimal reported = jdbc.queryForObject(
                "SELECT COALESCE(SUM(good_quantity), 0) FROM mo_process_report WHERE work_order_id = ?",
                BigDecimal.class,
                id);
        BigDecimal reportedGood = reported == null ? BigDecimal.ZERO : reported;
        BigDecimal completed = (BigDecimal) order.get("completedQuantity");
        BigDecimal available = reportedGood.subtract(completed);
        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.CONFLICT, "没有已报工待入库数量");
        }
        BigDecimal quantity = request.goodQuantity == null ? available : request.goodQuantity;
        if (quantity.compareTo(available) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "完工入库数量超过已报工待入库数量");
        }
        Long warehouseId = request.warehouseId == null
                ? ((Number) order.get("warehouseId")).longValue()
                : request.warehouseId;
        requireWarehouse(warehouseId);
        Long productId = ((Number) order.get("productId")).longValue();
        BigDecimal unitCost = jdbc.queryForObject(
                "SELECT standard_cost FROM erp_material WHERE id = ?", BigDecimal.class, productId);
        BigDecimal safeUnitCost = unitCost == null ? BigDecimal.ZERO : unitCost;
        String finishNo = ErpSupport.documentNo("MF");
        jdbc.update(
                "INSERT INTO mo_finish " +
                        "(finish_no, work_order_id, finish_date, warehouse_id, location_id, batch_no, " +
                        "total_cost, status, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'POSTED', ?, ?)",
                finishNo,
                id,
                request.actionDate == null ? new Date(System.currentTimeMillis())
                        : ErpSupport.parseDate(request.actionDate),
                warehouseId,
                request.locationId == null ? 0L : request.locationId,
                request.batchNo == null ? "" : request.batchNo,
                quantity.multiply(safeUnitCost),
                request.remark,
                user.userId);
        Long finishId = idOf("SELECT id FROM mo_finish WHERE finish_no = ?", finishNo);
        jdbc.update(
                "INSERT INTO mo_finish_item (finish_id, material_id, quantity, unit_cost) " +
                        "VALUES (?, ?, ?, ?)",
                finishId,
                productId,
                quantity,
                safeUnitCost);
        inventoryService.changeStock(
                productId,
                warehouseId,
                request.locationId,
                request.batchNo,
                quantity,
                safeUnitCost,
                "MO_FINISH",
                finishNo,
                finishId,
                user.userId,
                "生产完工入库");
        BigDecimal newCompleted = completed.add(quantity);
        BigDecimal planned = (BigDecimal) order.get("plannedQuantity");
        jdbc.update(
                "UPDATE mo_work_order SET completed_quantity = ?, status = ? WHERE id = ?",
                newCompleted,
                newCompleted.compareTo(planned) >= 0 ? "COMPLETED" : "IN_PROGRESS",
                id);
        return detail(id);
    }

    private Map<String, Object> lockedOrder(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, product_id AS productId, planned_quantity AS plannedQuantity, " +
                        "completed_quantity AS completedQuantity, default_warehouse_id AS warehouseId, " +
                        "status FROM mo_work_order WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "生产工单不存在");
        }
        return rows.get(0);
    }

    private void requireProduct(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_material WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "产品物料不存在或已停用");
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

    private long countStatus(String status) {
        Long value = jdbc.queryForObject(
                "SELECT COUNT(*) FROM mo_work_order WHERE status = ?", Long.class, status);
        return value == null ? 0 : value;
    }

    private Map<String, Object> row(
            List<Map<String, Object>> rows,
            String key,
            Long id,
            String message) {
        for (Map<String, Object> row : rows) {
            if (((Number) row.get(key)).longValue() == id) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private Long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
