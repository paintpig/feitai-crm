package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ProductionMapper;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductionService {

    private final ProductionMapper mapper;
    private final InventoryService inventoryService;
    private final ErpMasterService masterService;

    public ProductionService(
            ProductionMapper mapper,
            InventoryService inventoryService,
            ErpMasterService masterService) {
        this.mapper = mapper;
        this.inventoryService = inventoryService;
        this.masterService = masterService;
    }

    public List<Map<String, Object>> workOrders() {
        return mapper.workOrders();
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
        result.put("materials", mapper.materials(id));
        result.put("reports", mapper.reports(id));
        return result;
    }

    @Transactional
    public Map<String, Object> create(ErpDtos.WorkOrderRequest request, CurrentUser user) {
        requireProduct(request.productId);
        Long bomId = request.bomId == null ? masterService.findActiveBom(request.productId) : request.bomId;
        Integer bomMatches = mapper.activeBomMatchCount(bomId, request.productId);
        if (bomMatches == null || bomMatches == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BOM与产品不匹配或未启用");
        }
        Long warehouseId = request.warehouseId == null
                ? masterService.defaultWarehouseId()
                : request.warehouseId;
        requireWarehouse(warehouseId);
        String documentNo = ErpSupport.documentNo("MO");
        mapper.insertWorkOrder(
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
        Long id = idOf(mapper.findWorkOrderIdByNo(documentNo));
        List<Map<String, Object>> bomItems = mapper.bomSnapshotSource(bomId);
        for (Map<String, Object> item : bomItems) {
            BigDecimal lossMultiplier = BigDecimal.ONE.add(
                    ((BigDecimal) item.get("lossRate")).divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            BigDecimal required = request.plannedQuantity
                    .multiply((BigDecimal) item.get("quantity"))
                    .multiply(lossMultiplier)
                    .setScale(4, RoundingMode.HALF_UP);
            mapper.insertBomSnapshot(
                    id,
                    ((Number) item.get("materialId")).longValue(),
                    required,
                    (BigDecimal) item.get("standardCost"));
        }
        return detail(id);
    }

    @Transactional
    public Map<String, Object> release(Long id) {
        Map<String, Object> order = lockedOrder(id);
        if (!"DRAFT".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿工单可以下达");
        }
        mapper.releaseWorkOrder(id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> issue(Long id, CurrentUser user) {
        Map<String, Object> order = lockedOrder(id);
        if (!"RELEASED".equals(order.get("status")) && !"IN_PROGRESS".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "工单下达后才能领料");
        }
        List<Map<String, Object>> materials = mapper.outstandingMaterials(id);
        if (materials.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "工单物料已全部领用");
        }
        Long warehouseId = ((Number) order.get("warehouseId")).longValue();
        String issueNo = ErpSupport.documentNo("MI");
        mapper.insertIssue(issueNo, id, warehouseId, user.userId);
        Long issueId = idOf(mapper.findIssueIdByNo(issueNo));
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
            mapper.insertIssueItem(
                    issueId,
                    ((Number) item.get("id")).longValue(),
                    materialId,
                    quantity);
            mapper.addIssuedQuantity(((Number) item.get("id")).longValue(), quantity);
        }
        mapper.markInProgress(id);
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
        BigDecimal reported = mapper.reportedGoodQuantity(id);
        if (reported != null && reported.add(good).compareTo(planned) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "报工数量超过工单剩余可完工数量");
        }
        mapper.insertReport(
                id,
                StringUtils.hasText(request.processName) ? request.processName.trim() : "总装",
                request.actionDate == null ? new Date(System.currentTimeMillis())
                        : ErpSupport.parseDate(request.actionDate),
                good,
                defect,
                user.employeeId,
                request.remark,
                user.userId);
        mapper.markInProgress(id);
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
        BigDecimal reported = mapper.reportedGoodQuantity(id);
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
        BigDecimal unitCost = mapper.materialStandardCost(productId);
        BigDecimal safeUnitCost = unitCost == null ? BigDecimal.ZERO : unitCost;
        String finishNo = ErpSupport.documentNo("MF");
        mapper.insertFinish(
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
        Long finishId = idOf(mapper.findFinishIdByNo(finishNo));
        mapper.insertFinishItem(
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
        mapper.updateCompleted(
                id,
                newCompleted,
                newCompleted.compareTo(planned) >= 0 ? "COMPLETED" : "IN_PROGRESS");
        return detail(id);
    }

    private Map<String, Object> lockedOrder(Long id) {
        List<Map<String, Object>> rows = mapper.lockedOrder(id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "生产工单不存在");
        }
        return rows.get(0);
    }

    private void requireProduct(Long id) {
        Integer count = mapper.activeProductCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "产品物料不存在或已停用");
        }
    }

    private void requireWarehouse(Long id) {
        Integer count = mapper.activeWarehouseCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    private long countStatus(String status) {
        Long value = mapper.countByStatus(status);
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

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
