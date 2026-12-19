package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ProductionMapper;
import com.feitai.crm.model.production.BomSnapshotSource;
import com.feitai.crm.model.production.ProductionOutstandingMaterial;
import com.feitai.crm.model.production.ProductionSummary;
import com.feitai.crm.model.production.ProductionWorkOrderLock;
import com.feitai.crm.model.production.WorkOrderDetail;
import com.feitai.crm.model.production.WorkOrderView;
import com.feitai.crm.security.CurrentUser;
import org.springframework.beans.BeanUtils;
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

    public PageResult<WorkOrderView> workOrders(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchKeyword(keyword);
        long total = mapper.countWorkOrders(search);
        return new PageResult<>(
                mapper.workOrders(search, PageParams.offset(page, pageSize), pageSize),
                total,
                page,
                pageSize);
    }

    public ProductionSummary summary() {
        return mapper.statusSummary();
    }

    public WorkOrderDetail detail(Long id) {
        WorkOrderView row = mapper.workOrder(id);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "生产工单不存在");
        }
        WorkOrderDetail result = new WorkOrderDetail();
        BeanUtils.copyProperties(row, result);
        result.setMaterials(mapper.materials(id));
        result.setReports(mapper.reports(id));
        return result;
    }

    @Transactional
    public WorkOrderDetail create(ErpDtos.WorkOrderRequest request, CurrentUser user) {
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
        List<BomSnapshotSource> bomItems = mapper.bomSnapshotSource(bomId);
        for (BomSnapshotSource item : bomItems) {
            BigDecimal lossMultiplier = BigDecimal.ONE.add(
                    item.getLossRate().divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            BigDecimal required = request.plannedQuantity
                    .multiply(item.getQuantity())
                    .multiply(lossMultiplier)
                    .setScale(4, RoundingMode.HALF_UP);
            mapper.insertBomSnapshot(
                    id,
                    item.getMaterialId(),
                    required,
                    item.getStandardCost());
        }
        return detail(id);
    }

    @Transactional
    public WorkOrderDetail release(Long id) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"DRAFT".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿工单可以下达");
        }
        mapper.releaseWorkOrder(id);
        return detail(id);
    }

    @Transactional
    public WorkOrderDetail issue(Long id, CurrentUser user) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"RELEASED".equals(order.getStatus())
                && !"IN_PROGRESS".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "工单下达后才能领料");
        }
        List<ProductionOutstandingMaterial> materials = mapper.outstandingMaterials(id);
        if (materials.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "工单物料已全部领用");
        }
        Long warehouseId = order.getWarehouseId();
        String issueNo = ErpSupport.documentNo("MI");
        mapper.insertIssue(issueNo, id, warehouseId, user.userId);
        Long issueId = idOf(mapper.findIssueIdByNo(issueNo));
        for (ProductionOutstandingMaterial item : materials) {
            BigDecimal quantity = item.getQuantity();
            Long materialId = item.getMaterialId();
            inventoryService.changeStock(
                    materialId,
                    warehouseId,
                    0L,
                    "",
                    quantity.negate(),
                    item.getUnitCost(),
                    "MO_ISSUE",
                    issueNo,
                    issueId,
                    user.userId,
                    "生产工单领料");
            mapper.insertIssueItem(
                    issueId,
                    item.getId(),
                    materialId,
                    quantity);
            mapper.addIssuedQuantity(item.getId(), quantity);
        }
        mapper.markInProgress(id);
        return detail(id);
    }

    @Transactional
    public WorkOrderDetail report(
            Long id,
            ErpDtos.ProductionActionRequest request,
            CurrentUser user) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"RELEASED".equals(order.getStatus())
                && !"IN_PROGRESS".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能报工");
        }
        BigDecimal good = ErpSupport.decimal(request.goodQuantity);
        BigDecimal defect = ErpSupport.decimal(request.defectQuantity);
        if (good.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "本次报工合格数量必须大于 0");
        }
        BigDecimal planned = order.getPlannedQuantity();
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
    public WorkOrderDetail finish(
            Long id,
            ErpDtos.ProductionActionRequest request,
            CurrentUser user) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"RELEASED".equals(order.getStatus())
                && !"IN_PROGRESS".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能完工入库");
        }
        BigDecimal reported = mapper.reportedGoodQuantity(id);
        BigDecimal reportedGood = reported == null ? BigDecimal.ZERO : reported;
        BigDecimal completed = order.getCompletedQuantity();
        BigDecimal available = reportedGood.subtract(completed);
        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.CONFLICT, "没有已报工待入库数量");
        }
        BigDecimal quantity = request.goodQuantity == null ? available : request.goodQuantity;
        if (quantity.compareTo(available) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "完工入库数量超过已报工待入库数量");
        }
        Long warehouseId = request.warehouseId == null
                ? order.getWarehouseId()
                : request.warehouseId;
        requireWarehouse(warehouseId);
        Long productId = order.getProductId();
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
        BigDecimal planned = order.getPlannedQuantity();
        mapper.updateCompleted(
                id,
                newCompleted,
                newCompleted.compareTo(planned) >= 0 ? "COMPLETED" : "IN_PROGRESS");
        return detail(id);
    }

    private ProductionWorkOrderLock lockedOrder(Long id) {
        ProductionWorkOrderLock order = mapper.lockedOrder(id);
        if (order == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "生产工单不存在");
        }
        return order;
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

    private String searchKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? "%" + keyword.trim() + "%" : null;
    }

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
