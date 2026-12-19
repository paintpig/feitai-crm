package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.EquipmentDtos;
import com.feitai.crm.mapper.EquipmentMapper;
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

    public Map<String, Object> summary() {
        return equipmentMapper.summary();
    }

    public List<Map<String, Object>> devices() {
        return equipmentMapper.devices();
    }

    public Map<String, Object> references() {
        return equipmentMapper.references();
    }

    public List<Map<String, Object>> checkTemplates(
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
    public Map<String, Object> createDevice(EquipmentDtos.DeviceRequest request) {
        validateDeviceReferences(request.workshopId, request.lineId);
        Long id = equipmentMapper.insertDevice(
                request,
                request.purchaseDate == null || request.purchaseDate.trim().isEmpty()
                        ? null
                        : date(request.purchaseDate),
                request.maintenanceCycleDays == null ? 30 : request.maintenanceCycleDays,
                request.status == null ? 1 : request.status);
        return row(equipmentMapper.devices(), "id", id, "设备不存在");
    }

    @Transactional
    public Map<String, Object> updateDevice(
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
        return row(equipmentMapper.devices(), "id", id, "设备不存在");
    }

    public List<Map<String, Object>> checks() {
        return equipmentMapper.checks();
    }

    @Transactional
    public Map<String, Object> createCheck(
            EquipmentDtos.CheckRequest request,
            CurrentUser user) {
        Map<String, Object> device = requireDevice(request.equipmentId);
        String equipmentType = text(device.get("equipmentType"));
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
        Map<String, Object> record =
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
            recordId = number(record.get("id"));
            if ("CANCELLED".equals(record.get("status"))) {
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
        return row(equipmentMapper.checks(), "id", recordId, "点检记录不存在");
    }

    public List<Map<String, Object>> downtimes() {
        return equipmentMapper.downtimes();
    }

    @Transactional
    public Map<String, Object> createDowntime(
            EquipmentDtos.DowntimeRequest request,
            CurrentUser user) {
        Map<String, Object> device = requireDevice(request.equipmentId);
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
        return row(equipmentMapper.downtimes(), "id", id, "停机记录不存在");
    }

    @Transactional
    public Map<String, Object> closeDowntime(Long id) {
        Map<String, Object> record = lockedDowntime(id);
        if (!"OPEN".equals(record.get("status"))) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有停机中的记录可以恢复");
        }
        equipmentMapper.closeDowntime(id);
        syncEquipmentStatus(number(record.get("equipmentId")));
        return row(equipmentMapper.downtimes(), "id", id, "停机记录不存在");
    }

    @Transactional
    public void cancelDowntime(Long id) {
        Map<String, Object> record = lockedDowntime(id);
        if (!"OPEN".equals(record.get("status"))) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有停机中的记录可以作废");
        }
        equipmentMapper.cancelDowntime(id);
        syncEquipmentStatus(number(record.get("equipmentId")));
    }

    public List<Map<String, Object>> maintenances() {
        return equipmentMapper.maintenances();
    }

    @Transactional
    public Map<String, Object> createMaintenance(
            EquipmentDtos.MaintenanceRequest request,
            CurrentUser user) {
        requireDevice(request.equipmentId);
        if (request.downtimeId != null) {
            Map<String, Object> downtime = lockedDowntime(request.downtimeId);
            if (number(downtime.get("equipmentId")).longValue()
                    != request.equipmentId.longValue()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "停机记录与所选设备不一致");
            }
            if (!"OPEN".equals(downtime.get("status"))) {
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
        return row(equipmentMapper.maintenances(), "id", id, "维保工单不存在");
    }

    @Transactional
    public Map<String, Object> startMaintenance(Long id) {
        Map<String, Object> record = lockedMaintenance(id);
        if (!"PENDING".equals(record.get("status"))) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "只有待执行的维保工单可以开始");
        }
        requireDevice(number(record.get("equipmentId")));
        equipmentMapper.startMaintenance(id);
        syncEquipmentStatus(number(record.get("equipmentId")));
        return row(equipmentMapper.maintenances(), "id", id, "维保工单不存在");
    }

    @Transactional
    public Map<String, Object> completeMaintenance(
            Long id,
            EquipmentDtos.MaintenanceCompleteRequest request,
            CurrentUser user) {
        Map<String, Object> record = lockedMaintenance(id);
        String status = text(record.get("status"));
        if (!"PENDING".equals(status) && !"IN_PROGRESS".equals(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "当前维保工单不能验收");
        }
        Long equipmentId = number(record.get("equipmentId"));
        requireDevice(equipmentId);
        Long downtimeId = record.get("downtimeId") == null
                ? null
                : number(record.get("downtimeId"));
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
                Map<String, Object> device = requireDevice(equipmentId);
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
        return row(equipmentMapper.maintenances(), "id", id, "维保工单不存在");
    }

    @Transactional
    public void cancelMaintenance(Long id) {
        Map<String, Object> record = lockedMaintenance(id);
        if (!"PENDING".equals(record.get("status"))
                && !"IN_PROGRESS".equals(record.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前维保工单不能作废");
        }
        equipmentMapper.cancelMaintenance(id);
        syncEquipmentStatus(number(record.get("equipmentId")));
    }

    public List<Map<String, Object>> spareParts() {
        return equipmentMapper.spareParts();
    }

    public List<Map<String, Object>> spareInventory() {
        return equipmentMapper.spareInventory();
    }

    @Transactional
    public Map<String, Object> createSparePart(EquipmentDtos.SparePartRequest request) {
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
        return row(equipmentMapper.spareParts(), "id", id, "备件不存在");
    }

    @Transactional
    public Map<String, Object> updateSparePart(
            Long id,
            EquipmentDtos.SparePartRequest request) {
        Map<String, Object> existing =
                row(equipmentMapper.spareParts(), "id", id, "备件不存在");
        Long materialId = number(existing.get("materialId"));
        validateSupplier(request.supplierId);
        equipmentMapper.updateMaterial(
                materialId,
                request,
                ErpSupport.decimal(request.referencePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status);
        equipmentMapper.updateSparePart(
                id,
                request,
                request.status == null ? 1 : request.status);
        return row(equipmentMapper.spareParts(), "id", id, "备件不存在");
    }

    public List<Map<String, Object>> spareInbounds() {
        return equipmentMapper.spareInbounds();
    }

    @Transactional
    public Map<String, Object> createSpareInbound(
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
        return row(equipmentMapper.spareInbounds(), "id", id, "备件入库单不存在");
    }

    @Transactional
    public Map<String, Object> postSpareInbound(Long id, CurrentUser user) {
        Map<String, Object> document = lockedInbound(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以过账");
        }
        List<Map<String, Object>> items = equipmentMapper.inboundItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "入库明细为空");
        }
        for (Map<String, Object> item : items) {
            requireMaterial(number(item.get("materialId")));
            validateWarehouseLocation(
                    number(item.get("warehouseId")),
                    number(item.get("locationId")));
            inventoryService.changeStockExact(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    "SPARE",
                    decimal(item.get("quantity")),
                    decimal(item.get("unitCost")),
                    "SPARE_IN",
                    text(document.get("inboundNo")),
                    id,
                    userId(user),
                    "设备备件入库");
        }
        equipmentMapper.markInboundPosted(id, userId(user));
        return row(equipmentMapper.spareInbounds(), "id", id, "备件入库单不存在");
    }

    @Transactional
    public void cancelSpareInbound(Long id) {
        Map<String, Object> document = lockedInbound(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以作废");
        }
        equipmentMapper.cancelInbound(id);
    }

    public List<Map<String, Object>> spareIssues() {
        return equipmentMapper.spareIssues();
    }

    @Transactional
    public Map<String, Object> createSpareIssue(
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
        return row(equipmentMapper.spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public Map<String, Object> postSpareIssue(Long id, CurrentUser user) {
        Map<String, Object> document = lockedIssue(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以过账");
        }
        List<Map<String, Object>> items = equipmentMapper.issueItems(id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "领用明细为空");
        }
        for (Map<String, Object> item : items) {
            requireMaterial(number(item.get("materialId")));
            validateWarehouseLocation(number(item.get("warehouseId")), null);
            inventoryService.decreaseStockFifo(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    null,
                    "",
                    decimal(item.get("quantity")),
                    decimal(item.get("unitCost")),
                    "SPARE_OUT",
                    text(document.get("issueNo")),
                    id,
                    userId(user),
                    "设备维修备件领用");
        }
        equipmentMapper.markIssuePosted(id, userId(user));
        if (document.get("maintenanceId") != null) {
            equipmentMapper.addMaintenanceCost(
                    number(document.get("maintenanceId")),
                    decimal(document.get("totalAmount")));
        }
        return row(equipmentMapper.spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public Map<String, Object> reverseSpareIssue(Long id, CurrentUser user) {
        Map<String, Object> document = lockedIssue(id);
        if (!"POSTED".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账领用单可以退回");
        }
        List<Map<String, Object>> stockRows =
                equipmentMapper.issueStockRows(id);
        if (stockRows.isEmpty()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "找不到原领用扣减记录，不能退回");
        }
        for (Map<String, Object> item : stockRows) {
            inventoryService.changeStockExact(
                    number(item.get("materialId")),
                    number(item.get("warehouseId")),
                    number(item.get("locationId")),
                    text(item.get("batchNo")),
                    decimal(item.get("quantity")),
                    decimal(item.get("unitCost")),
                    "SPARE_RETURN",
                    text(document.get("issueNo")) + "-R",
                    id,
                    userId(user),
                    "设备备件领用退回");
        }
        equipmentMapper.markIssueReversed(id);
        if (document.get("maintenanceId") != null) {
            equipmentMapper.subtractMaintenanceCost(
                    number(document.get("maintenanceId")),
                    decimal(document.get("totalAmount")));
        }
        return row(equipmentMapper.spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public void cancelSpareIssue(Long id) {
        Map<String, Object> document = lockedIssue(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以作废");
        }
        equipmentMapper.cancelIssue(id);
    }

    private Map<String, Object> requireDevice(Long id) {
        Map<String, Object> device = equipmentMapper.lockedDevice(id);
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
            Map<String, Object> device,
            EquipmentDtos.DowntimeRequest request) {
        if (request.lineId != null) {
            Long workshopId = device.get("workshopId") == null
                    ? null
                    : number(device.get("workshopId"));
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
            Map<String, Object> device,
            String downtimeType,
            String reason,
            String handler,
            EquipmentDtos.DowntimeRequest request,
            CurrentUser user) {
        Long equipmentId = number(device.get("id"));
        Long lineId = request != null && request.lineId != null
                ? request.lineId
                : device.get("lineId") == null ? null : number(device.get("lineId"));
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

    private Map<String, Object> lockedDowntime(Long id) {
        Map<String, Object> record = equipmentMapper.lockedDowntime(id);
        if (record == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "停机记录不存在");
        }
        return record;
    }

    private Map<String, Object> lockedMaintenance(Long id) {
        Map<String, Object> record = equipmentMapper.lockedMaintenance(id);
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

    private Map<String, Object> lockedInbound(Long id) {
        Map<String, Object> document = equipmentMapper.lockedInbound(id);
        if (document == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "备件入库单不存在");
        }
        return document;
    }

    private Map<String, Object> lockedIssue(Long id) {
        Map<String, Object> document = equipmentMapper.lockedIssue(id);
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

    private Map<String, Object> row(
            List<Map<String, Object>> rows,
            String key,
            Long id,
            String message) {
        for (Map<String, Object> row : rows) {
            if (number(row.get(key)).longValue() == id.longValue()) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private Long number(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return Long.parseLong(String.valueOf(value));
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
        return value == null ? "" : String.valueOf(value);
    }
}
