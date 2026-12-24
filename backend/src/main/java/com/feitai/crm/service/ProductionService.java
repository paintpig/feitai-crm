package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ProductionDtos;
import com.feitai.crm.mapper.ProductionMapper;
import com.feitai.crm.model.inventory.InventoryStockAllocation;
import com.feitai.crm.model.production.BomSnapshotSource;
import com.feitai.crm.model.production.ProductionConfiguration;
import com.feitai.crm.model.production.ProductionOutstandingMaterial;
import com.feitai.crm.model.production.ProductionRouteItemView;
import com.feitai.crm.model.production.ProductionRouteView;
import com.feitai.crm.model.production.ProductionSourceOrderReference;
import com.feitai.crm.model.production.ProductionSummary;
import com.feitai.crm.model.production.ProductionTraceability;
import com.feitai.crm.model.production.ProductionWorkOrderLock;
import com.feitai.crm.model.production.RouteSnapshotSource;
import com.feitai.crm.model.production.WorkOrderDetail;
import com.feitai.crm.model.production.WorkOrderRouteStep;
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

    public ProductionConfiguration configuration() {
        List<ProductionRouteView> routes = mapper.routes(null);
        Map<Long, List<ProductionRouteItemView>> itemsByRoute = new LinkedHashMap<>();
        for (ProductionRouteItemView item : mapper.routeItems(null)) {
            itemsByRoute.computeIfAbsent(item.getRouteId(), key -> new ArrayList<>()).add(item);
        }
        for (ProductionRouteView route : routes) {
            route.setItems(itemsByRoute.getOrDefault(route.getId(), Collections.emptyList()));
        }
        return new ProductionConfiguration(
                routes,
                mapper.processes(),
                mapper.workshops(),
                mapper.productionLines(),
                mapper.shifts(),
                mapper.equipment());
    }

    public List<ProductionSourceOrderReference> sourceOrders(String keyword) {
        return mapper.sourceOrders(searchKeyword(keyword));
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
        result.setRouteSteps(mapper.workOrderRouteSteps(id));
        result.setIssueLots(mapper.issueLots(id));
        return result;
    }

    public ProductionTraceability trace(String batchNo) {
        String safeBatchNo = StringUtils.hasText(batchNo) ? batchNo.trim() : "";
        if (safeBatchNo.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请输入生产批次或成品批次");
        }
        WorkOrderView workOrder = mapper.traceWorkOrder(safeBatchNo);
        if (workOrder == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "未找到该批次的工单追溯记录");
        }
        return traceForWorkOrder(safeBatchNo, workOrder);
    }

    public List<ProductionTraceability> traceByRawMaterialBatch(String batchNo) {
        String safeBatchNo = StringUtils.hasText(batchNo) ? batchNo.trim() : "";
        if (safeBatchNo.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请输入原料批次");
        }
        List<WorkOrderView> workOrders = mapper.traceWorkOrdersByRawBatch(safeBatchNo);
        List<ProductionTraceability> result = new ArrayList<>();
        for (WorkOrderView workOrder : workOrders) {
            result.add(traceForWorkOrder(safeBatchNo, workOrder));
        }
        return result;
    }

    private ProductionTraceability traceForWorkOrder(
            String searchBatchNo,
            WorkOrderView workOrder) {
        ProductionTraceability traceability = new ProductionTraceability();
        traceability.setSearchBatchNo(searchBatchNo);
        traceability.setWorkOrder(workOrder);
        traceability.setRouteSteps(mapper.workOrderRouteSteps(workOrder.getId()));
        traceability.setReports(mapper.reports(workOrder.getId()));
        traceability.setMaterialLots(mapper.issueLots(workOrder.getId()));
        traceability.setFinishedLots(mapper.finishedLots(workOrder.getId()));
        return traceability;
    }

    @Transactional
    public ProductionRouteView createRoute(ProductionDtos.RouteRequest request) {
        requireProduct(request.productId);
        if (!StringUtils.hasText(request.routeCode) || !StringUtils.hasText(request.routeName)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "路线编码和路线名称不能为空");
        }
        String routeCode = request.routeCode.trim();
        String versionNo = StringUtils.hasText(request.versionNo)
                ? request.versionNo.trim()
                : "V1.0";
        Integer duplicate = mapper.routeCodeVersionCount(routeCode, versionNo);
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "同一路线编码和版本已存在");
        }
        requireWorkshop(request.workshopId);
        requireLine(request.lineId, request.workshopId);
        validateRouteSteps(request.items);
        Date effectiveDate = parseOptionalDate(request.effectiveDate);
        Date expiryDate = parseOptionalDate(request.expiryDate);
        if (effectiveDate != null && expiryDate != null && expiryDate.before(effectiveDate)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "失效日期不能早于生效日期");
        }
        mapper.insertRoute(
                routeCode,
                request.routeName.trim(),
                request.productId,
                versionNo,
                effectiveDate,
                expiryDate,
                request.workshopId,
                request.lineId,
                request.status == null ? 1 : request.status,
                request.remark);
        Long routeId = idOf(mapper.findRouteIdByCodeVersion(routeCode, versionNo));
        for (ProductionDtos.RouteItemRequest item : request.items) {
            int inserted = mapper.insertRouteItem(
                    routeId,
                    item.processId,
                    item.stepNo,
                    ErpSupport.decimal(item.standardMinutes),
                    Boolean.TRUE.equals(item.keyStep),
                    Boolean.TRUE.equals(item.qcStep),
                    trimToNull(item.equipmentType),
                    trimToNull(item.standardParameters),
                    trimToNull(item.remark));
            if (inserted == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "工序不存在或已停用");
            }
        }
        for (ProductionRouteView route : mapper.routes(request.productId)) {
            if (routeId.equals(route.getId())) {
                route.setItems(mapper.routeItems(request.productId).stream()
                        .filter(item -> routeId.equals(item.getRouteId()))
                        .collect(java.util.stream.Collectors.toList()));
                return route;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "工艺路线保存失败");
    }

    @Transactional
    public WorkOrderDetail create(ProductionDtos.WorkOrderRequest request, CurrentUser user) {
        requireProduct(request.productId);
        Long bomId = request.bomId == null
                ? masterService.findActiveBom(request.productId)
                : request.bomId;
        Integer bomMatches = mapper.activeBomMatchCount(bomId, request.productId);
        if (bomMatches == null || bomMatches == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BOM与产品不匹配或未启用");
        }
        Long warehouseId = request.warehouseId == null
                ? masterService.defaultWarehouseId()
                : request.warehouseId;
        requireWarehouse(warehouseId);

        ProductionRouteView route = mapper.activeRouteForProduct(
                request.routeId,
                request.productId);
        if (request.routeId != null && route == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "工艺路线不存在、未启用或与产品不匹配");
        }

        Long workshopId = request.workshopId == null && route != null
                ? route.getWorkshopId()
                : request.workshopId;
        Long lineId = request.lineId == null && route != null
                ? route.getLineId()
                : request.lineId;
        requireWorkshop(workshopId);
        requireLine(lineId, workshopId);
        requireShift(request.shiftId);

        Long sourceOrderItemId = null;
        if (request.sourceOrderId != null) {
            sourceOrderItemId = mapper.sourceOrderItemId(request.sourceOrderId, request.productId);
            if (sourceOrderItemId == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "来源销售订单不存在、已关闭或不包含当前生产产品");
            }
        }

        String productionBatchNo = StringUtils.hasText(request.productionBatchNo)
                ? request.productionBatchNo.trim()
                : ErpSupport.documentNo("PB");
        if (productionBatchNo.length() > 64) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "生产批次号不能超过 64 个字符");
        }
        Integer batchCount = mapper.productionBatchCount(productionBatchNo);
        if (batchCount != null && batchCount > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "生产批次号已存在");
        }

        String documentNo = ErpSupport.documentNo("MO");
        mapper.insertWorkOrder(
                documentNo,
                productionBatchNo,
                request.sourceOrderId,
                sourceOrderItemId,
                request.productId,
                bomId,
                route == null ? null : route.getId(),
                route == null ? null : route.getVersionNo(),
                workshopId,
                lineId,
                request.shiftId,
                request.plannedQuantity,
                parseOptionalDate(request.startDate),
                parseOptionalDate(request.dueDate),
                StringUtils.hasText(request.priority) ? request.priority : "NORMAL",
                warehouseId,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findWorkOrderIdByNo(documentNo));
        for (BomSnapshotSource item : mapper.bomSnapshotSource(bomId)) {
            BigDecimal baseOutputQuantity = item.getBaseOutputQuantity();
            if (baseOutputQuantity == null
                    || baseOutputQuantity.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "BOM 基准产出数量必须大于 0");
            }
            BigDecimal lossMultiplier = BigDecimal.ONE.add(
                    item.getLossRate().divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            BigDecimal required = request.plannedQuantity
                    .multiply(item.getQuantity())
                    .divide(baseOutputQuantity, 10, RoundingMode.HALF_UP)
                    .multiply(lossMultiplier)
                    .setScale(4, RoundingMode.HALF_UP);
            mapper.insertBomSnapshot(
                    id,
                    item.getMaterialId(),
                    required,
                    item.getStandardCost());
        }
        if (route != null) {
            List<RouteSnapshotSource> steps = mapper.routeSnapshotSource(route.getId());
            if (steps.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "所选工艺路线尚未配置工序");
            }
            for (RouteSnapshotSource step : steps) {
                mapper.insertWorkOrderRoute(
                        id,
                        route.getId(),
                        step.getId(),
                        step.getStepNo(),
                        step.getProcessId(),
                        step.getProcessCode(),
                        step.getProcessName(),
                        step.getStandardMinutes(),
                        step.getKeyStep(),
                        step.getQcStep(),
                        step.getEquipmentType(),
                        step.getStandardParameters(),
                        step.getRemark());
            }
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
            mapper.insertIssueItem(issueId, item.getId(), materialId, quantity);
            Long issueItemId = idOf(mapper.findIssueItemId(issueId, item.getId()));
            List<InventoryStockAllocation> allocations = inventoryService.consumeStockFifo(
                    materialId,
                    warehouseId,
                    quantity,
                    item.getUnitCost(),
                    "MO_ISSUE",
                    issueNo,
                    issueId,
                    user.userId,
                    "生产工单按实际批次 FIFO 领料");
            for (InventoryStockAllocation allocation : allocations) {
                mapper.insertIssueLot(
                        issueItemId,
                        id,
                        materialId,
                        allocation.getStockId(),
                        warehouseId,
                        allocation.getLocationId(),
                        allocation.getBatchNo(),
                        allocation.getQuantity(),
                        allocation.getUnitCost());
            }
            mapper.addIssuedQuantity(item.getId(), quantity);
        }
        mapper.markInProgress(id);
        return detail(id);
    }

    @Transactional
    public WorkOrderDetail report(
            Long id,
            ProductionDtos.ProductionActionRequest request,
            CurrentUser user) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"RELEASED".equals(order.getStatus())
                && !"IN_PROGRESS".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能报工");
        }
        BigDecimal good = ErpSupport.decimal(request.goodQuantity);
        BigDecimal defect = ErpSupport.decimal(request.defectQuantity);
        BigDecimal rework = ErpSupport.decimal(request.reworkQuantity);
        BigDecimal scrap = ErpSupport.decimal(request.scrapQuantity);
        if (defect.compareTo(BigDecimal.ZERO) < 0
                || rework.compareTo(BigDecimal.ZERO) < 0
                || scrap.compareTo(BigDecimal.ZERO) < 0
                || (request.inputQuantity != null
                && request.inputQuantity.compareTo(BigDecimal.ZERO) < 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "报工数量不能为负数");
        }
        if (good.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "本次报工合格数量必须大于 0");
        }
        WorkOrderRouteStep step = resolveRouteStep(id, request);
        BigDecimal reported = step == null
                ? mapper.reportedGoodQuantity(id)
                : mapper.reportedStepGoodQuantity(id, step.getStepNo());
        BigDecimal safeReported = reported == null ? BigDecimal.ZERO : reported;
        BigDecimal planned = order.getPlannedQuantity();
        if (safeReported.add(good).compareTo(planned) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "报工数量超过工单剩余可完工数量");
        }
        if (rework.add(scrap).compareTo(defect) > 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "返工数量与报废数量之和不能超过不良数量");
        }

        if (step != null) {
            validatePreviousSteps(id, step, safeReported.add(good));
        }
        BigDecimal input = request.inputQuantity == null
                ? good.add(defect)
                : ErpSupport.decimal(request.inputQuantity);
        if (input.compareTo(good.add(defect)) < 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "投入数量不能小于合格数量与不良数量之和");
        }
        requireEquipment(request.equipmentId, order.getWorkshopId());
        requireShift(request.shiftId);
        Timestamp startedAt = parseOptionalTimestamp(request.startedAt);
        Timestamp endedAt = parseOptionalTimestamp(request.endedAt);
        if (startedAt != null && endedAt != null && endedAt.before(startedAt)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "结束时间不能早于开始时间");
        }

        String processName = step != null
                ? step.getProcessName()
                : StringUtils.hasText(request.processName)
                        ? request.processName.trim()
                        : "总装";
        mapper.insertReport(
                id,
                step == null ? null : step.getRouteItemId(),
                step == null ? request.stepNo : step.getStepNo(),
                step == null ? trimToNull(request.processCode) : step.getProcessCode(),
                processName,
                request.actionDate == null
                        ? new Date(System.currentTimeMillis())
                        : ErpSupport.parseDate(request.actionDate),
                input,
                good,
                defect,
                rework,
                scrap,
                user.employeeId,
                request.equipmentId,
                trimToNull(request.workstation),
                request.shiftId == null ? order.getShiftId() : request.shiftId,
                startedAt,
                endedAt,
                request.remark,
                user.userId);
        mapper.markInProgress(id);
        return detail(id);
    }

    @Transactional
    public WorkOrderDetail finish(
            Long id,
            ProductionDtos.ProductionActionRequest request,
            CurrentUser user) {
        ProductionWorkOrderLock order = lockedOrder(id);
        if (!"RELEASED".equals(order.getStatus())
                && !"IN_PROGRESS".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前工单状态不能完工入库");
        }
        BigDecimal reportedGood = completionReportedQuantity(order);
        BigDecimal completed = order.getCompletedQuantity();
        BigDecimal available = reportedGood.subtract(completed);
        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.CONFLICT, "没有已报工待入库数量");
        }
        BigDecimal quantity = request.goodQuantity == null ? available : request.goodQuantity;
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "完工入库数量必须大于 0");
        }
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
        String finishedBatchNo = StringUtils.hasText(request.batchNo)
                ? request.batchNo.trim()
                : order.getProductionBatchNo();
        if (finishedBatchNo.length() > 64) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "成品批次号不能超过 64 个字符");
        }
        String finishNo = ErpSupport.documentNo("MF");
        mapper.insertFinish(
                finishNo,
                id,
                order.getProductionBatchNo(),
                request.actionDate == null
                        ? new Date(System.currentTimeMillis())
                        : ErpSupport.parseDate(request.actionDate),
                warehouseId,
                request.locationId == null ? 0L : request.locationId,
                finishedBatchNo,
                quantity.multiply(safeUnitCost),
                request.remark,
                user.userId);
        Long finishId = idOf(mapper.findFinishIdByNo(finishNo));
        mapper.insertFinishItem(
                finishId,
                productId,
                quantity,
                safeUnitCost);
        inventoryService.increaseStockWithQualityHold(
                productId,
                warehouseId,
                request.locationId,
                finishedBatchNo,
                quantity,
                safeUnitCost,
                "MO_FINISH",
                finishNo,
                finishId,
                "FQC",
                finishId,
                order.getWorkOrderNo(),
                user.userId,
                "生产完工入库，待 FQC 放行");
        BigDecimal newCompleted = completed.add(quantity);
        BigDecimal planned = order.getPlannedQuantity();
        mapper.updateCompleted(
                id,
                newCompleted,
                newCompleted.compareTo(planned) >= 0 ? "COMPLETED" : "IN_PROGRESS");
        return detail(id);
    }

    private BigDecimal completionReportedQuantity(ProductionWorkOrderLock order) {
        List<WorkOrderRouteStep> steps = mapper.workOrderRouteSteps(order.getId());
        if (steps.isEmpty()) {
            BigDecimal reported = mapper.reportedGoodQuantity(order.getId());
            return reported == null ? BigDecimal.ZERO : reported;
        }
        WorkOrderRouteStep finalStep = steps.get(steps.size() - 1);
        BigDecimal reported = mapper.reportedStepGoodQuantity(
                order.getId(),
                finalStep.getStepNo());
        return reported == null ? BigDecimal.ZERO : reported;
    }

    private WorkOrderRouteStep resolveRouteStep(
            Long workOrderId,
            ProductionDtos.ProductionActionRequest request) {
        List<WorkOrderRouteStep> steps = mapper.workOrderRouteSteps(workOrderId);
        if (steps.isEmpty()) {
            if (request.routeItemId != null || request.stepNo != null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "当前工单未绑定工艺路线，不能指定工艺步骤");
            }
            return null;
        }
        if (request.routeItemId != null) {
            for (WorkOrderRouteStep step : steps) {
                if (request.routeItemId.equals(step.getRouteItemId())) {
                    validateRouteStepIdentity(step, request);
                    return step;
                }
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "所选工序不属于当前工单工艺路线");
        }
        if (request.stepNo != null) {
            for (WorkOrderRouteStep step : steps) {
                if (request.stepNo.equals(step.getStepNo())) {
                    validateRouteStepIdentity(step, request);
                    return step;
                }
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "工序序号不在当前工单工艺路线中");
        }
        List<WorkOrderRouteStep> matches = new ArrayList<>();
        for (WorkOrderRouteStep step : steps) {
            if ((StringUtils.hasText(request.processCode)
                    && request.processCode.trim().equals(step.getProcessCode()))
                    || (StringUtils.hasText(request.processName)
                    && request.processName.trim().equals(step.getProcessName()))) {
                matches.add(step);
            }
        }
        if (matches.size() == 1) {
            return matches.get(0);
        }
        throw new ApiException(
                HttpStatus.BAD_REQUEST,
                matches.isEmpty()
                        ? "所选工序不在当前工单工艺路线中"
                        : "工艺路线中存在同名工序，请指定工序步骤");
    }

    private void validateRouteStepIdentity(
            WorkOrderRouteStep step,
            ProductionDtos.ProductionActionRequest request) {
        if (StringUtils.hasText(request.processCode)
                && !request.processCode.trim().equals(step.getProcessCode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "工序编码与工艺路线步骤不一致");
        }
    }

    private void validatePreviousSteps(
            Long workOrderId,
            WorkOrderRouteStep selected,
            BigDecimal currentGood) {
        for (WorkOrderRouteStep step : mapper.workOrderRouteSteps(workOrderId)) {
            if (step.getStepNo() >= selected.getStepNo()) {
                continue;
            }
            BigDecimal previousGood = mapper.reportedStepGoodQuantity(
                    workOrderId,
                    step.getStepNo());
            if (previousGood == null || previousGood.compareTo(currentGood) < 0) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "上一道工序合格数量不足，不能报工：" + step.getProcessName());
            }
        }
    }

    private void validateRouteSteps(List<ProductionDtos.RouteItemRequest> items) {
        List<Integer> steps = new ArrayList<>();
        for (ProductionDtos.RouteItemRequest item : items) {
            if (item.stepNo == null || item.stepNo <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "工序序号必须大于 0");
            }
            if (steps.contains(item.stepNo)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "工艺路线中的工序序号不能重复");
            }
            steps.add(item.stepNo);
        }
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
        if (id == null) {
            return;
        }
        Integer count = mapper.activeWarehouseCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    private void requireWorkshop(Long id) {
        if (id == null) {
            return;
        }
        Integer count = mapper.activeWorkshopCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "车间不存在或已停用");
        }
    }

    private void requireLine(Long id, Long workshopId) {
        if (id == null) {
            return;
        }
        Integer count = mapper.activeLineCount(id, workshopId);
        if (count == null || count == 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    workshopId == null ? "生产线不存在或已停用" : "生产线不属于所选车间");
        }
    }

    private void requireShift(Long id) {
        if (id == null) {
            return;
        }
        Integer count = mapper.activeShiftCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "班次不存在或已停用");
        }
    }

    private void requireEquipment(Long id, Long workshopId) {
        if (id == null) {
            return;
        }
        Integer count = mapper.activeEquipmentCount(id, workshopId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "设备不存在、已停用或不属于当前车间");
        }
    }

    private Date parseOptionalDate(String value) {
        return StringUtils.hasText(value) ? ErpSupport.parseDate(value.trim()) : null;
    }

    private Timestamp parseOptionalTimestamp(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().replace('T', ' ');
        if (normalized.length() == 10) {
            normalized += " 00:00:00";
        }
        try {
            return Timestamp.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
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
