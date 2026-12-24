package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.EquipmentDtos;
import com.feitai.crm.mapper.EquipmentMapper;
import com.feitai.crm.model.equipment.*;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EquipmentService {

    private final EquipmentMapper equipmentMapper;
    private final InventoryService inventoryService;

    public EquipmentService(
            EquipmentMapper equipmentMapper,
            InventoryService inventoryService) {
        this.equipmentMapper = equipmentMapper;
        this.inventoryService = inventoryService;
    }

    public EquipmentSummary summary() {
        return equipmentMapper.summary();
    }

    public PageResult<EquipmentDevice> devices(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.devices(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countDevices(search),
                currentPage,
                size);
    }

    public EquipmentReferences references() {
        return equipmentMapper.references();
    }

    public List<CheckTemplate> checkTemplates(
            Long equipmentId,
            String equipmentType) {
        String type = equipmentType;
        if (equipmentId != null) {
            type = equipmentMapper.equipmentType(equipmentId);
        }
        if (!StringUtils.hasText(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择设备或设备类型");
        }
        return equipmentMapper.templatesByType(type);
    }

    @Transactional
    public EquipmentDevice createDevice(EquipmentDtos.DeviceRequest request) {
        validateDeviceReferences(request.workshopId, request.lineId);
        Long id = equipmentMapper.insertDevice(
                request,
                request.purchaseDate == null || request.purchaseDate.trim().isEmpty()
                        ? null
                        : date(request.purchaseDate),
                request.maintenanceCycleDays == null ? 30 : request.maintenanceCycleDays,
                request.status == null ? 1 : request.status);
        return deviceDetail(id);
    }

    @Transactional
    public EquipmentDevice updateDevice(
            Long id,
            EquipmentDtos.DeviceRequest request) {
        requireDevice(id);
        validateDeviceReferences(request.workshopId, request.lineId);
        int openDowntime = equipmentMapper.openDowntimeCount(id);
        int activeMaintenance = equipmentMapper.activeMaintenanceCount(id);
        if (request.status != null
                && request.status == 4
                && (openDowntime > 0 || activeMaintenance > 0)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "存在未结束停机和维保任务，不能报废设备");
        }
        int status = openDowntime > 0 ? 3 : activeMaintenance > 0 ? 2
                : request.status == null ? 1 : request.status;
        equipmentMapper.updateDevice(
                id,
                request,
                request.purchaseDate == null || request.purchaseDate.trim().isEmpty()
                        ? null
                        : date(request.purchaseDate),
                request.maintenanceCycleDays == null ? 30 : request.maintenanceCycleDays,
                status);
        return deviceDetail(id);
    }

    public PageResult<CheckRecord> checks(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.checks(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countChecks(search),
                currentPage,
                size);
    }

    @Transactional
    public CheckRecord createCheck(
            EquipmentDtos.CheckRequest request,
            CurrentUser user) {
        EquipmentDevice device = requireDevice(request.equipmentId);
        String equipmentType = device.getEquipmentType();
        if (!StringUtils.hasText(equipmentType)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "该设备未配置设备类型，无法匹配点检模板");
        }
        long distinct = request.items.stream()
                .map(item -> item.templateId)
                .distinct()
                .count();
        if (distinct != request.items.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "同一次点检不能重复选择相同项目");
        }

        Date checkDate = date(request.checkDate);
        Date month = Date.valueOf(checkDate.toLocalDate().withDayOfMonth(1));
        CheckRecord record =
                equipmentMapper.lockedRecord(request.equipmentId, month);
        Long recordId;
        if (record == null) {
            recordId = equipmentMapper.insertRecord(
                    request.equipmentId,
                    month,
                    checkerName(request.checker, user),
                    request.remark,
                    userId(user));
        } else {
            recordId = record.getId();
            if ("CANCELLED".equals(record.getStatus())) {
                throw new ApiException(HttpStatus.CONFLICT, "该月点检记录已作废");
            }
            equipmentMapper.updateRecord(
                    recordId,
                    checkerName(request.checker, user),
                    request.remark);
        }

        Integer linkedOrders = equipmentMapper.linkedOrderCount(recordId, checkDate);
        if (linkedOrders != null && linkedOrders > 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "该日期点检已关联停机或维保，不能覆盖");
        }
        equipmentMapper.deleteItems(recordId, checkDate);

        for (EquipmentDtos.CheckItemRequest item : request.items) {
            requireTemplate(item.templateId, equipmentType);
            Long downtimeId = null;
            Long maintenanceId = null;
            if ("NG".equals(item.result)) {
                if (!StringUtils.hasText(item.abnormalDescription)) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "NG 项目必须填写异常描述");
                }
                if (Boolean.TRUE.equals(request.autoCreateOrder)) {
                    downtimeId = openDowntime(request.equipmentId);
                    if (downtimeId == null) {
                        downtimeId = createDowntimeRecord(
                                device,
                                "FAULT",
                                "点检异常自动停机：" + item.abnormalDescription,
                                checkerName(request.checker, user),
                                null,
                                user);
                    }
                    maintenanceId = activeMaintenance(downtimeId);
                    if (maintenanceId == null) {
                        maintenanceId = createMaintenanceRecord(
                                request.equipmentId,
                                downtimeId,
                                "FAULT",
                                "点检异常自动维修：" + item.abnormalDescription,
                                checkerName(request.checker, user),
                                user);
                    }
                    syncEquipmentStatus(request.equipmentId);
                }
            }
            equipmentMapper.insertItem(
                    recordId,
                    request.equipmentId,
                    item.templateId,
                    checkDate,
                    item.result,
                    item.abnormalDescription,
                    downtimeId,
                    maintenanceId,
                    checkerName(request.checker, user));
        }
        return checkDetail(recordId);
    }

    public PageResult<DowntimeRecord> downtimes(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.downtimes(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countDowntimes(search),
                currentPage,
                size);
    }

    @Transactional
    public DowntimeRecord createDowntime(
            EquipmentDtos.DowntimeRequest request,
            CurrentUser user) {
        EquipmentDevice device = requireDevice(request.equipmentId);
        validateDowntimeReferences(device, request);
        if (openDowntime(request.equipmentId) != null) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "该设备已有未结束的停机记录");
        }
        Long id = createDowntimeRecord(
                device,
                request.downtimeType,
                request.reason,
                request.handler,
                request,
                user);
        syncEquipmentStatus(request.equipmentId);
        return downtimeDetail(id);
    }

    @Transactional
    public DowntimeRecord closeDowntime(Long id) {
        DowntimeRecord record = lockedDowntime(id);
        if (!"OPEN".equals(record.getStatus())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有停机中的记录可以恢复");
        }
        equipmentMapper.closeDowntime(id);
        syncEquipmentStatus(record.getEquipmentId());
        return downtimeDetail(id);
    }

    @Transactional
    public void cancelDowntime(Long id) {
        DowntimeRecord record = lockedDowntime(id);
        if (!"OPEN".equals(record.getStatus())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有停机中的记录可以作废");
        }
        equipmentMapper.cancelDowntime(id);
        syncEquipmentStatus(record.getEquipmentId());
    }

    public PageResult<MaintenanceRecord> maintenances(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.maintenances(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countMaintenances(search),
                currentPage,
                size);
    }

    @Transactional
    public MaintenanceRecord createMaintenance(
            EquipmentDtos.MaintenanceRequest request,
            CurrentUser user) {
        requireDevice(request.equipmentId);
        if (request.downtimeId != null) {
            DowntimeRecord downtime = lockedDowntime(request.downtimeId);
            if (downtime.getEquipmentId().longValue()
                    != request.equipmentId.longValue()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "停机记录与所选设备不一致");
            }
            if (!"OPEN".equals(downtime.getStatus())) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "只能为停机中的记录创建维保工单");
            }
        }
        Long id = createMaintenanceRecord(
                request.equipmentId,
                request.downtimeId,
                request.maintenanceType,
                request.content,
                request.maintainer,
                user);
        equipmentMapper.setMaintenancePlan(
                id,
                timestamp(request.planStartTime),
                timestamp(request.planEndTime),
                request.remark);
        return maintenanceDetail(id);
    }

    @Transactional
    public MaintenanceRecord startMaintenance(Long id) {
        MaintenanceRecord record = lockedMaintenance(id);
        if (!"PENDING".equals(record.getStatus())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有待执行的维保工单可以开始");
        }
        requireDevice(record.getEquipmentId());
        equipmentMapper.startMaintenance(id);
        syncEquipmentStatus(record.getEquipmentId());
        return maintenanceDetail(id);
    }

    @Transactional
    public MaintenanceRecord completeMaintenance(
            Long id,
            EquipmentDtos.MaintenanceCompleteRequest request,
            CurrentUser user) {
        MaintenanceRecord record = lockedMaintenance(id);
        String status = record.getStatus();
        if (!"PENDING".equals(status) && !"IN_PROGRESS".equals(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "当前维保工单不能验收");
        }
        Long equipmentId = record.getEquipmentId();
        requireDevice(equipmentId);
        Long downtimeId = record.getDowntimeId();
        String checker = StringUtils.hasText(request.checker)
                ? request.checker.trim()
                : user == null ? "系统" : user.fullName;
        equipmentMapper.completeMaintenance(
                id,
                checker,
                request.result,
                ErpSupport.decimal(request.costAmount),
                StringUtils.hasText(request.content) ? request.content.trim() : null,
                request.remark);

        if ("PASS".equals(request.result)) {
            if (downtimeId != null) {
                equipmentMapper.closeDowntimeForMaintenance(downtimeId);
            }
            equipmentMapper.markLastMaintenanceDate(equipmentId);
            syncEquipmentStatus(equipmentId);
        } else {
            if (downtimeId == null) {
                EquipmentDevice device = requireDevice(equipmentId);
                createDowntimeRecord(
                        device,
                        "FAULT",
                        "维保验收不合格，设备继续停机",
                        checker,
                        null,
                        user);
            } else {
                equipmentMapper.reopenDowntime(downtimeId);
            }
            syncEquipmentStatus(equipmentId);
        }
        return maintenanceDetail(id);
    }

    @Transactional
    public void cancelMaintenance(Long id) {
        MaintenanceRecord record = lockedMaintenance(id);
        if (!"PENDING".equals(record.getStatus())
                && !"IN_PROGRESS".equals(record.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "当前维保工单不能作废");
        }
        equipmentMapper.cancelMaintenance(id);
        syncEquipmentStatus(record.getEquipmentId());
    }

    public PageResult<SparePart> spareParts(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.spareParts(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countSpareParts(search),
                currentPage,
                size);
    }

    public PageResult<SpareInventoryLine> spareInventory(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.spareInventory(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countSpareInventory(search),
                currentPage,
                size);
    }

    @Transactional
    public SparePart createSparePart(EquipmentDtos.SparePartRequest request) {
        if (equipmentMapper.sparePartCodeCount(request.partCode.trim()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "备件编码已存在");
        }
        validateSupplier(request.supplierId);
        Long categoryId = equipmentMapper.sparePartCategoryId();
        Long materialId = equipmentMapper.insertMaterial(
                request,
                categoryId,
                ErpSupport.decimal(request.referencePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status);
        Long id = equipmentMapper.insertSparePart(
                request,
                materialId,
                request.status == null ? 1 : request.status);
        return sparePartDetail(id);
    }

    @Transactional
    public SparePart updateSparePart(
            Long id,
            EquipmentDtos.SparePartRequest request) {
        SparePart existing = sparePartDetail(id);
        Long materialId = existing.getMaterialId();
        validateSupplier(request.supplierId);
        equipmentMapper.updateMaterial(
                materialId,
                request,
                ErpSupport.decimal(request.referencePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status);
        equipmentMapper.syncMaterialCompatibility(materialId);
        equipmentMapper.updateSparePart(
                id,
                request,
                request.status == null ? 1 : request.status);
        return sparePartDetail(id);
    }

    public PageResult<SpareInbound> spareInbounds(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.spareInbounds(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countSpareInbounds(search),
                currentPage,
                size);
    }

    @Transactional
    public SpareInbound createSpareInbound(
            EquipmentDtos.SpareInboundRequest request,
            CurrentUser user) {
        validateSupplier(request.supplierId);
        BigDecimal total = BigDecimal.ZERO;
        for (EquipmentDtos.SpareInboundItemRequest item : request.items) {
            requireSparePart(item.sparePartId);
            validateWarehouseLocation(item.warehouseId, item.locationId);
            total = total.add(
                    ErpSupport.decimal(item.quantity)
                            .multiply(ErpSupport.decimal(item.unitCost)));
        }
        Long id = equipmentMapper.insertInbound(
                request.inboundDate == null || request.inboundDate.trim().isEmpty()
                        ? Date.valueOf(LocalDate.now())
                        : date(request.inboundDate),
                request.sourceType,
                request.supplierId,
                request.sourceNo,
                total,
                request.remark,
                userId(user));
        for (EquipmentDtos.SpareInboundItemRequest item : request.items) {
            Long materialId = spareMaterialId(item.sparePartId);
            equipmentMapper.insertInboundItem(
                    id,
                    item.sparePartId,
                    item.warehouseId,
                    item.locationId == null ? 0L : item.locationId,
                    item.quantity,
                    ErpSupport.decimal(item.unitCost),
                    item.remark);
            requireMaterial(materialId);
        }
        return spareInboundDetail(id);
    }

    @Transactional
    public SpareInbound postSpareInbound(Long id, CurrentUser user) {
        SpareInbound document = lockedInbound(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以过账");
        }
        List<InboundItem> items = equipmentMapper.inboundItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "入库明细为空");
        }
        for (InboundItem item : items) {
            requireMaterial(item.getMaterialId());
            validateWarehouseLocation(
                    item.getWarehouseId(),
                    item.getLocationId());
            inventoryService.changeStockExact(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    "SPARE",
                    item.getQuantity(),
                    item.getUnitCost(),
                    "SPARE_IN",
                    document.getInboundNo(),
                    id,
                    userId(user),
                    "设备备件入库");
        }
        equipmentMapper.markInboundPosted(id, userId(user));
        return spareInboundDetail(id);
    }

    @Transactional
    public void cancelSpareInbound(Long id) {
        SpareInbound document = lockedInbound(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以作废");
        }
        equipmentMapper.cancelInbound(id);
    }

    public PageResult<SpareIssue> spareIssues(
            Integer page,
            Integer pageSize,
            String keyword) {
        int currentPage = PageParams.page(page);
        int size = PageParams.pageSize(pageSize);
        String search = normalizeKeyword(keyword);
        return new PageResult<>(
                equipmentMapper.spareIssues(
                        search,
                        size,
                        PageParams.offset(currentPage, size)),
                equipmentMapper.countSpareIssues(search),
                currentPage,
                size);
    }

    @Transactional
    public SpareIssue createSpareIssue(
            EquipmentDtos.SpareIssueRequest request,
            CurrentUser user) {
        requireDevice(request.equipmentId);
        validateMaintenance(request.maintenanceId, request.equipmentId);
        validateDepartment(request.departmentId);
        BigDecimal total = BigDecimal.ZERO;
        for (EquipmentDtos.SpareIssueItemRequest item : request.items) {
            Long materialId = spareMaterialId(item.sparePartId);
            validateWarehouseLocation(item.warehouseId, null);
            BigDecimal unitCost =
                    equipmentMapper.currentSpareCost(materialId, item.warehouseId);
            total = total.add(
                    unitCost.multiply(ErpSupport.decimal(item.quantity)));
        }
        Long id = equipmentMapper.insertIssue(
                request.equipmentId,
                request.maintenanceId,
                request.departmentId,
                request.issueDate == null || request.issueDate.trim().isEmpty()
                        ? Date.valueOf(LocalDate.now())
                        : date(request.issueDate),
                StringUtils.hasText(request.requester)
                        ? request.requester.trim()
                        : user == null ? "系统" : user.fullName,
                total,
                request.remark,
                userId(user));
        for (EquipmentDtos.SpareIssueItemRequest item : request.items) {
            Long materialId = spareMaterialId(item.sparePartId);
            BigDecimal unitCost =
                    equipmentMapper.currentSpareCost(materialId, item.warehouseId);
            equipmentMapper.insertIssueItem(
                    id,
                    item.sparePartId,
                    item.warehouseId,
                    item.quantity,
                    unitCost,
                    item.remark);
        }
        return spareIssueDetail(id);
    }

    @Transactional
    public SpareIssue postSpareIssue(Long id, CurrentUser user) {
        SpareIssue document = lockedIssue(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以过账");
        }
        List<IssueItem> items = equipmentMapper.issueItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "领用明细为空");
        }
        for (IssueItem item : items) {
            requireMaterial(item.getMaterialId());
            validateWarehouseLocation(item.getWarehouseId(), null);
            inventoryService.decreaseStockFifo(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    null,
                    "",
                    item.getQuantity(),
                    item.getUnitCost(),
                    "SPARE_OUT",
                    document.getIssueNo(),
                    id,
                    userId(user),
                    "设备维修备件领用");
        }
        equipmentMapper.markIssuePosted(id, userId(user));
        if (document.getMaintenanceId() != null) {
            equipmentMapper.addMaintenanceCost(
                    document.getMaintenanceId(),
                    document.getTotalAmount());
        }
        return spareIssueDetail(id);
    }

    @Transactional
    public SpareIssue reverseSpareIssue(Long id, CurrentUser user) {
        SpareIssue document = lockedIssue(id);
        if (!"POSTED".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账领用单可以退回");
        }
        List<IssueStockRow> stockRows =
                equipmentMapper.issueStockRows(id);
        if (stockRows.isEmpty()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "找不到原领用扣减记录，不能退回");
        }
        for (IssueStockRow item : stockRows) {
            inventoryService.changeStockExact(
                    item.getMaterialId(),
                    item.getWarehouseId(),
                    item.getLocationId(),
                    item.getBatchNo(),
                    item.getQuantity(),
                    item.getUnitCost(),
                    "SPARE_RETURN",
                    document.getIssueNo() + "-R",
                    id,
                    userId(user),
                    "设备备件领用退回");
        }
        equipmentMapper.markIssueReversed(id);
        if (document.getMaintenanceId() != null) {
            equipmentMapper.subtractMaintenanceCost(
                    document.getMaintenanceId(),
                    document.getTotalAmount());
        }
        return spareIssueDetail(id);
    }

    @Transactional
    public void cancelSpareIssue(Long id) {
        SpareIssue document = lockedIssue(id);
        if (!"DRAFT".equals(document.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以作废");
        }
        equipmentMapper.cancelIssue(id);
    }

    private EquipmentDevice deviceDetail(Long id) {
        return requireDetail(
                equipmentMapper.deviceDetail(id),
                "设备不存在");
    }

    private CheckRecord checkDetail(Long id) {
        return requireDetail(
                equipmentMapper.checkDetail(id),
                "点检记录不存在");
    }

    private DowntimeRecord downtimeDetail(Long id) {
        return requireDetail(
                equipmentMapper.downtimeDetail(id),
                "停机记录不存在");
    }

    private MaintenanceRecord maintenanceDetail(Long id) {
        return requireDetail(
                equipmentMapper.maintenanceDetail(id),
                "维保工单不存在");
    }

    private SparePart sparePartDetail(Long id) {
        return requireDetail(
                equipmentMapper.sparePartDetail(id),
                "备件不存在");
    }

    private SpareInbound spareInboundDetail(Long id) {
        return requireDetail(
                equipmentMapper.spareInboundDetail(id),
                "备件入库单不存在");
    }

    private SpareIssue spareIssueDetail(Long id) {
        return requireDetail(
                equipmentMapper.spareIssueDetail(id),
                "备件领用单不存在");
    }

    private <T> T requireDetail(
            T detail,
            String message) {
        if (detail == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, message);
        }
        return detail;
    }

    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    private EquipmentDevice requireDevice(Long id) {
        EquipmentDevice device = equipmentMapper.lockedDevice(id);
        if (device == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "设备不存在或已报废");
        }
        return device;
    }

    private void validateDeviceReferences(Long workshopId, Long lineId) {
        if (workshopId != null && !equipmentMapper.workshopExists(workshopId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "车间不存在或已停用");
        }
        if (lineId != null) {
            if (workshopId == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "选择生产线时必须同时选择车间");
            }
            if (!equipmentMapper.lineBelongsToWorkshop(lineId, workshopId)) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "生产线不存在、已停用或不属于所选车间");
            }
        }
    }

    private void validateDowntimeReferences(
            EquipmentDevice device,
            EquipmentDtos.DowntimeRequest request) {
        if (request.lineId != null) {
            Long workshopId = device.getWorkshopId();
            if (workshopId == null) {
                if (!equipmentMapper.lineExists(request.lineId)) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "生产线不存在或已停用");
                }
            } else if (!equipmentMapper.lineBelongsToWorkshop(
                    request.lineId,
                    workshopId)) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "生产线不存在、已停用或不属于设备所在车间");
            }
        }
        if (request.shiftId != null && !equipmentMapper.shiftExists(request.shiftId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "班次不存在或已停用");
        }
    }

    private void requireTemplate(Long templateId, String equipmentType) {
        if (!equipmentMapper.templateExists(templateId, equipmentType)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "点检项目不存在或与设备类型不匹配");
        }
    }

    private Long openDowntime(Long equipmentId) {
        return equipmentMapper.openDowntime(equipmentId);
    }

    private Long activeMaintenance(Long downtimeId) {
        return equipmentMapper.activeMaintenance(downtimeId);
    }

    private Long createDowntimeRecord(
            EquipmentDevice device,
            String downtimeType,
            String reason,
            String handler,
            EquipmentDtos.DowntimeRequest request,
            CurrentUser user) {
        Long equipmentId = device.getId();
        Long lineId = request != null && request.lineId != null
                ? request.lineId
                : device.getLineId();
        Timestamp startedAt = request != null && StringUtils.hasText(request.startedAt)
                ? timestamp(request.startedAt)
                : new Timestamp(System.currentTimeMillis());
        return equipmentMapper.insertDowntime(
                equipmentId,
                lineId,
                request == null ? null : request.shiftId,
                downtimeType,
                startedAt,
                reason,
                handler,
                userId(user));
    }

    private Long createMaintenanceRecord(
            Long equipmentId,
            Long downtimeId,
            String maintenanceType,
            String content,
            String maintainer,
            CurrentUser user) {
        return equipmentMapper.insertMaintenance(
                equipmentId,
                downtimeId,
                maintenanceType,
                content,
                maintainer,
                userId(user));
    }

    private void syncEquipmentStatus(Long equipmentId) {
        equipmentMapper.syncEquipmentStatus(equipmentId);
    }

    private DowntimeRecord lockedDowntime(Long id) {
        DowntimeRecord record = equipmentMapper.lockedDowntime(id);
        if (record == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "停机记录不存在");
        }
        return record;
    }

    private MaintenanceRecord lockedMaintenance(Long id) {
        MaintenanceRecord record = equipmentMapper.lockedMaintenance(id);
        if (record == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "维保工单不存在");
        }
        return record;
    }

    private void validateSupplier(Long id) {
        if (id != null && !equipmentMapper.supplierExists(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "供应商不存在");
        }
    }

    private Long spareMaterialId(Long sparePartId) {
        Long materialId = equipmentMapper.spareMaterialId(sparePartId);
        if (materialId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "备件不存在或已停用");
        }
        return materialId;
    }

    private void requireSparePart(Long id) {
        spareMaterialId(id);
    }

    private void requireMaterial(Long id) {
        if (!equipmentMapper.materialExists(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "备件物料不存在或已停用");
        }
    }

    private void validateWarehouseLocation(Long warehouseId, Long locationId) {
        if (!equipmentMapper.warehouseExists(warehouseId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
        if (locationId != null
                && locationId > 0
                && !equipmentMapper.locationBelongsToWarehouse(
                        locationId,
                        warehouseId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "库位不存在或不属于所选仓库");
        }
    }

    private void validateMaintenance(Long maintenanceId, Long equipmentId) {
        if (maintenanceId != null
                && !equipmentMapper.maintenanceCanBeIssued(
                        maintenanceId,
                        equipmentId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "维保工单不存在、已作废或与设备不匹配");
        }
    }

    private void validateDepartment(Long departmentId) {
        if (departmentId != null && !equipmentMapper.departmentExists(departmentId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "部门不存在或已停用");
        }
    }

    private SpareInbound lockedInbound(Long id) {
        SpareInbound document = equipmentMapper.lockedInbound(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "备件入库单不存在");
        }
        return document;
    }

    private SpareIssue lockedIssue(Long id) {
        SpareIssue document = equipmentMapper.lockedIssue(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "备件领用单不存在");
        }
        return document;
    }

    private Date date(String value) {
        if (!StringUtils.hasText(value)) {
            return Date.valueOf(LocalDate.now());
        }
        try {
            return Date.valueOf(LocalDate.parse(value.trim()));
        } catch (RuntimeException error) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "日期格式应为 yyyy-MM-dd");
        }
    }

    private Timestamp timestamp(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().replace('T', ' ');
        try {
            if (normalized.length() == 16) {
                normalized += ":00";
            }
            return Timestamp.valueOf(normalized);
        } catch (RuntimeException error) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private String checkerName(String checker, CurrentUser user) {
        if (StringUtils.hasText(checker)) {
            return checker.trim();
        }
        return user == null ? "系统" : user.fullName;
    }

    private Long userId(CurrentUser user) {
        return user == null ? 0L : user.userId;
    }

}
