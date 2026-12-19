package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.EquipmentDtos;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EquipmentService {

    private static final DateTimeFormatter NUMBER_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbc;
    private final InventoryService inventoryService;

    public EquipmentService(JdbcTemplate jdbc, InventoryService inventoryService) {
        this.jdbc = jdbc;
        this.inventoryService = inventoryService;
    }

    public Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalDevices", count(
                "SELECT COUNT(*) FROM erp_equipment WHERE status <> 4"));
        result.put("normalDevices", count(
                "SELECT COUNT(*) FROM erp_equipment WHERE status = 1"));
        result.put("maintenanceDevices", count(
                "SELECT COUNT(*) FROM erp_equipment WHERE status = 2"));
        result.put("stoppedDevices", count(
                "SELECT COUNT(*) FROM erp_equipment WHERE status = 3"));
        result.put("openDowntime", count(
                "SELECT COUNT(*) FROM eq_downtime WHERE status = 'OPEN'"));
        result.put("pendingMaintenance", count(
                "SELECT COUNT(*) FROM eq_maintenance WHERE status IN ('PENDING','IN_PROGRESS')"));
        result.put("overdueMaintenance", count(
                "SELECT COUNT(*) FROM erp_equipment e WHERE e.status <> 4 " +
                        "AND DATE_ADD(COALESCE(e.last_maintenance_date, e.purchase_date, CURRENT_DATE), " +
                        "INTERVAL e.maintenance_cycle_days DAY) < CURRENT_DATE"));
        result.put("lowSpareParts", count(
                "SELECT COUNT(*) FROM eq_spare_part p " +
                        "JOIN erp_material m ON m.id = p.material_id AND m.deleted = 0 " +
                        "WHERE p.deleted = 0 AND p.status = 1 AND " +
                        "COALESCE((SELECT SUM(s.quantity) FROM inv_stock s WHERE s.material_id = p.material_id), 0) " +
                        "<= m.safety_stock"));
        result.put("downtimeMinutesMonth", number(jdbc.queryForList(
                "SELECT COALESCE(SUM(duration_minutes), 0) AS value FROM eq_downtime " +
                        "WHERE status = 'CLOSED' " +
                        "AND started_at >= DATE_FORMAT(CURRENT_DATE, '%Y-%m-01') " +
                        "AND started_at < DATE_ADD(CURRENT_DATE, INTERVAL 1 DAY)"
        ).get(0).get("value")));
        result.put("checkNgCountMonth", count(
                "SELECT COUNT(*) FROM eq_check_item WHERE check_result = 'NG' " +
                        "AND check_date >= DATE_FORMAT(CURRENT_DATE, '%Y-%m-01') " +
                        "AND check_date <= CURRENT_DATE"));
        return result;
    }

    public List<Map<String, Object>> devices() {
        return jdbc.queryForList(
                "SELECT e.id, e.equipment_code AS equipmentCode, e.equipment_name AS equipmentName, " +
                        "e.equipment_type AS equipmentType, e.specification, e.manufacturer, " +
                        "e.purchase_date AS purchaseDate, e.maintenance_cycle_days AS maintenanceCycleDays, " +
                        "e.last_maintenance_date AS lastMaintenanceDate, " +
                        "DATE_ADD(COALESCE(e.last_maintenance_date, e.purchase_date, CURRENT_DATE), " +
                        "INTERVAL e.maintenance_cycle_days DAY) AS nextMaintenanceDate, " +
                        "CASE WHEN DATE_ADD(COALESCE(e.last_maintenance_date, e.purchase_date, CURRENT_DATE), " +
                        "INTERVAL e.maintenance_cycle_days DAY) < CURRENT_DATE THEN 1 ELSE 0 END AS overdue, " +
                        "e.manager_name AS managerName, e.status, " +
                        "CASE e.status WHEN 1 THEN '正常' WHEN 2 THEN '维修中' " +
                        "WHEN 3 THEN '停机' WHEN 4 THEN '报废' ELSE '停用' END AS statusName, " +
                        "e.workshop_id AS workshopId, ws.workshop_name AS workshopName, " +
                        "e.line_id AS lineId, pl.line_name AS lineName, e.remark " +
                        "FROM erp_equipment e " +
                        "LEFT JOIN erp_workshop ws ON ws.id = e.workshop_id " +
                        "LEFT JOIN erp_production_line pl ON pl.id = e.line_id " +
                        "ORDER BY e.status, e.equipment_code");
    }

    public Map<String, Object> references() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("workshops", jdbc.queryForList(
                "SELECT id, workshop_code AS workshopCode, workshop_name AS workshopName " +
                        "FROM erp_workshop WHERE status = 1 ORDER BY workshop_code"));
        result.put("lines", jdbc.queryForList(
                "SELECT id, line_code AS lineCode, line_name AS lineName, workshop_id AS workshopId " +
                        "FROM erp_production_line WHERE status = 1 ORDER BY line_code"));
        result.put("shifts", jdbc.queryForList(
                "SELECT id, shift_code AS shiftCode, shift_name AS shiftName, start_time AS startTime, " +
                        "end_time AS endTime FROM erp_shift WHERE status = 1 ORDER BY shift_code"));
        result.put("warehouses", jdbc.queryForList(
                "SELECT id, warehouse_code AS warehouseCode, warehouse_name AS warehouseName " +
                        "FROM erp_warehouse WHERE deleted = 0 AND status = 1 ORDER BY warehouse_code"));
        result.put("locations", jdbc.queryForList(
                "SELECT id, warehouse_id AS warehouseId, location_code AS locationCode, " +
                        "location_name AS locationName FROM erp_location WHERE status = 1 " +
                        "ORDER BY warehouse_id, location_code"));
        result.put("departments", jdbc.queryForList(
                "SELECT id, org_code AS departmentCode, org_name AS departmentName " +
                        "FROM sys_org_unit WHERE deleted = 0 AND status = 1 AND org_type = 'DEPARTMENT' " +
                        "ORDER BY sort_no, org_name"));
        result.put("suppliers", jdbc.queryForList(
                "SELECT id, supplier_code AS supplierCode, supplier_name AS supplierName " +
                        "FROM erp_supplier WHERE deleted = 0 AND status = 1 ORDER BY supplier_code"));
        return result;
    }

    public List<Map<String, Object>> checkTemplates(Long equipmentId, String equipmentType) {
        String type = equipmentType;
        if (equipmentId != null) {
            type = jdbc.queryForObject(
                    "SELECT equipment_type FROM erp_equipment WHERE id = ? AND status <> 4",
                    String.class,
                    equipmentId);
        }
        if (!StringUtils.hasText(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择设备或设备类型");
        }
        return jdbc.queryForList(
                "SELECT id, template_code AS templateCode, equipment_type AS equipmentType, " +
                        "item_name AS itemName, check_method AS checkMethod, sort_no AS sortNo " +
                        "FROM eq_check_template WHERE equipment_type = ? AND status = 1 " +
                        "ORDER BY sort_no, id",
                type);
    }

    @Transactional
    public Map<String, Object> createDevice(EquipmentDtos.DeviceRequest request) {
        validateDeviceReferences(request.workshopId, request.lineId);
        Long id = insertAndId(
                "INSERT INTO erp_equipment " +
                        "(equipment_code, equipment_name, equipment_type, specification, manufacturer, " +
                        "purchase_date, maintenance_cycle_days, manager_name, remark, workshop_id, line_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                request.equipmentCode.trim(),
                request.equipmentName.trim(),
                request.equipmentType,
                request.specification,
                request.manufacturer,
                request.purchaseDate == null || request.purchaseDate.trim().isEmpty()
                        ? null
                        : date(request.purchaseDate),
                request.maintenanceCycleDays == null ? 30 : request.maintenanceCycleDays,
                request.managerName,
                request.remark,
                request.workshopId,
                request.lineId,
                request.status == null ? 1 : request.status);
        return row(devices(), "id", id, "设备不存在");
    }

    @Transactional
    public Map<String, Object> updateDevice(Long id, EquipmentDtos.DeviceRequest request) {
        requireDevice(id);
        validateDeviceReferences(request.workshopId, request.lineId);
        int openDowntime = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eq_downtime WHERE equipment_id = ? AND status = 'OPEN'",
                Integer.class,
                id);
        int activeMaintenance = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eq_maintenance WHERE equipment_id = ? " +
                        "AND status IN ('PENDING','IN_PROGRESS')",
                Integer.class,
                id);
        int status = request.status == null ? 1 : request.status;
        if (status == 4 && (openDowntime > 0 || activeMaintenance > 0)) {
            throw new ApiException(HttpStatus.CONFLICT, "存在未结束停机和维保任务，不能报废设备");
        }
        status = openDowntime > 0 ? 3 : activeMaintenance > 0 ? 2 : status;
        jdbc.update(
                "UPDATE erp_equipment SET equipment_code = ?, equipment_name = ?, equipment_type = ?, " +
                        "specification = ?, manufacturer = ?, purchase_date = ?, " +
                        "maintenance_cycle_days = ?, manager_name = ?, remark = ?, workshop_id = ?, " +
                        "line_id = ?, status = ? WHERE id = ?",
                request.equipmentCode.trim(),
                request.equipmentName.trim(),
                request.equipmentType,
                request.specification,
                request.manufacturer,
                request.purchaseDate == null || request.purchaseDate.trim().isEmpty()
                        ? null
                        : date(request.purchaseDate),
                request.maintenanceCycleDays == null ? 30 : request.maintenanceCycleDays,
                request.managerName,
                request.remark,
                request.workshopId,
                request.lineId,
                status,
                id);
        return row(devices(), "id", id, "设备不存在");
    }

    public List<Map<String, Object>> checks() {
        return jdbc.queryForList(
                "SELECT r.id, r.check_no AS checkNo, r.check_month AS checkMonth, r.checker, " +
                        "r.status, r.confirmed_at AS confirmedAt, r.remark, " +
                        "e.id AS equipmentId, e.equipment_code AS equipmentCode, e.equipment_name AS equipmentName, " +
                        "(SELECT COUNT(*) FROM eq_check_item i WHERE i.record_id = r.id) AS itemCount, " +
                        "(SELECT COUNT(*) FROM eq_check_item i WHERE i.record_id = r.id AND i.check_result = 'NG') " +
                        "AS ngCount, r.created_at AS createdAt " +
                        "FROM eq_check_record r JOIN erp_equipment e ON e.id = r.equipment_id " +
                        "ORDER BY r.check_month DESC, r.id DESC");
    }

    @Transactional
    public Map<String, Object> createCheck(EquipmentDtos.CheckRequest request, CurrentUser user) {
        Map<String, Object> device = requireDevice(request.equipmentId);
        String equipmentType = text(device.get("equipmentType"));
        if (!StringUtils.hasText(equipmentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "该设备未配置设备类型，无法匹配点检模板");
        }
        long distinct = request.items.stream().map(item -> item.templateId).distinct().count();
        if (distinct != request.items.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "同一次点检不能重复选择相同项目");
        }

        Date checkDate = date(request.checkDate);
        Date month = Date.valueOf(checkDate.toLocalDate().withDayOfMonth(1));
        List<Map<String, Object>> records = jdbc.queryForList(
                "SELECT id, status FROM eq_check_record WHERE equipment_id = ? AND check_month = ? FOR UPDATE",
                request.equipmentId,
                month);
        Long recordId;
        if (records.isEmpty()) {
            recordId = insertAndId(
                    "INSERT INTO eq_check_record " +
                            "(check_no, equipment_id, check_month, checker, status, confirmed_at, remark, created_by) " +
                            "VALUES (?, ?, ?, ?, 'CONFIRMED', CURRENT_TIMESTAMP(3), ?, ?)",
                    number("CHECK", "eq_check_record", "check_no"),
                    request.equipmentId,
                    month,
                    checkerName(request.checker, user),
                    request.remark,
                    user == null ? 0L : user.userId);
        } else {
            recordId = number(records.get(0).get("id"));
            if ("CANCELLED".equals(records.get(0).get("status"))) {
                throw new ApiException(HttpStatus.CONFLICT, "该月点检记录已作废");
            }
            jdbc.update(
                    "UPDATE eq_check_record SET checker = ?, remark = ?, status = 'CONFIRMED', " +
                            "confirmed_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                    checkerName(request.checker, user),
                    request.remark,
                    recordId);
        }

        Integer linkedOrders = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eq_check_item WHERE record_id = ? AND check_date = ? " +
                        "AND (downtime_id IS NOT NULL OR maintenance_id IS NOT NULL)",
                Integer.class,
                recordId,
                checkDate);
        if (linkedOrders != null && linkedOrders > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该日期点检已关联停机或维保，不能覆盖");
        }
        jdbc.update(
                "DELETE FROM eq_check_item WHERE record_id = ? AND check_date = ?",
                recordId,
                checkDate);

        for (EquipmentDtos.CheckItemRequest item : request.items) {
            requireTemplate(item.templateId, equipmentType);
            Long downtimeId = null;
            Long maintenanceId = null;
            if ("NG".equals(item.result)) {
                if (!StringUtils.hasText(item.abnormalDescription)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "NG 项目必须填写异常描述");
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
            jdbc.update(
                    "INSERT INTO eq_check_item " +
                            "(record_id, equipment_id, template_id, check_date, check_result, " +
                            "abnormal_description, downtime_id, maintenance_id, checker) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        return row(checks(), "id", recordId, "点检记录不存在");
    }

    public List<Map<String, Object>> downtimes() {
        return jdbc.queryForList(
                "SELECT d.id, d.downtime_no AS downtimeNo, d.equipment_id AS equipmentId, " +
                        "e.equipment_code AS equipmentCode, e.equipment_name AS equipmentName, " +
                        "d.line_id AS lineId, pl.line_name AS lineName, d.shift_id AS shiftId, " +
                        "s.shift_name AS shiftName, d.downtime_type AS downtimeType, " +
                        "d.started_at AS startedAt, d.ended_at AS endedAt, d.duration_minutes AS durationMinutes, " +
                        "d.reason, d.handler, d.maintenance_id AS maintenanceId, d.status, " +
                        "d.created_at AS createdAt FROM eq_downtime d " +
                        "JOIN erp_equipment e ON e.id = d.equipment_id " +
                        "LEFT JOIN erp_production_line pl ON pl.id = d.line_id " +
                        "LEFT JOIN erp_shift s ON s.id = d.shift_id " +
                        "ORDER BY CASE d.status WHEN 'OPEN' THEN 0 ELSE 1 END, d.started_at DESC");
    }

    @Transactional
    public Map<String, Object> createDowntime(EquipmentDtos.DowntimeRequest request, CurrentUser user) {
        Map<String, Object> device = requireDevice(request.equipmentId);
        validateDowntimeReferences(device, request);
        if (openDowntime(request.equipmentId) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "该设备已有未结束的停机记录");
        }
        Long id = createDowntimeRecord(
                device,
                request.downtimeType,
                request.reason,
                request.handler,
                request,
                user);
        syncEquipmentStatus(request.equipmentId);
        return row(downtimes(), "id", id, "停机记录不存在");
    }

    @Transactional
    public Map<String, Object> closeDowntime(Long id) {
        Map<String, Object> record = lockedDowntime(id);
        if (!"OPEN".equals(record.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有停机中的记录可以恢复");
        }
        jdbc.update(
                "UPDATE eq_downtime SET ended_at = CURRENT_TIMESTAMP(3), " +
                        "duration_minutes = GREATEST(TIMESTAMPDIFF(MINUTE, started_at, CURRENT_TIMESTAMP), 0), " +
                        "status = 'CLOSED' WHERE id = ?",
                id);
        syncEquipmentStatus(number(record.get("equipmentId")));
        return row(downtimes(), "id", id, "停机记录不存在");
    }

    @Transactional
    public void cancelDowntime(Long id) {
        Map<String, Object> record = lockedDowntime(id);
        if (!"OPEN".equals(record.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有停机中的记录可以作废");
        }
        jdbc.update("UPDATE eq_downtime SET status = 'CANCELLED' WHERE id = ?", id);
        syncEquipmentStatus(number(record.get("equipmentId")));
    }

    public List<Map<String, Object>> maintenances() {
        return jdbc.queryForList(
                "SELECT m.id, m.maintenance_no AS maintenanceNo, m.equipment_id AS equipmentId, " +
                        "e.equipment_code AS equipmentCode, e.equipment_name AS equipmentName, " +
                        "m.downtime_id AS downtimeId, d.downtime_no AS downtimeNo, " +
                        "m.maintenance_type AS maintenanceType, m.plan_start_time AS planStartTime, " +
                        "m.plan_end_time AS planEndTime, m.actual_start_time AS actualStartTime, " +
                        "m.actual_end_time AS actualEndTime, m.content, m.maintainer, m.checker, " +
                        "m.check_time AS checkTime, m.check_result AS checkResult, " +
                        "m.cost_amount AS costAmount, m.status, m.remark, m.created_at AS createdAt " +
                        "FROM eq_maintenance m JOIN erp_equipment e ON e.id = m.equipment_id " +
                        "LEFT JOIN eq_downtime d ON d.id = m.downtime_id " +
                        "ORDER BY CASE m.status WHEN 'PENDING' THEN 0 WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, " +
                        "m.id DESC");
    }

    @Transactional
    public Map<String, Object> createMaintenance(
            EquipmentDtos.MaintenanceRequest request,
            CurrentUser user) {
        requireDevice(request.equipmentId);
        if (request.downtimeId != null) {
            Map<String, Object> downtime = lockedDowntime(request.downtimeId);
            if (number(downtime.get("equipmentId")).longValue() != request.equipmentId.longValue()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "停机记录与所选设备不一致");
            }
            if (!"OPEN".equals(downtime.get("status"))) {
                throw new ApiException(HttpStatus.CONFLICT, "只能为停机中的记录创建维保工单");
            }
        }
        Long id = createMaintenanceRecord(
                request.equipmentId,
                request.downtimeId,
                request.maintenanceType,
                request.content,
                request.maintainer,
                user);
        jdbc.update(
                "UPDATE eq_maintenance SET plan_start_time = ?, plan_end_time = ?, remark = ? WHERE id = ?",
                timestamp(request.planStartTime),
                timestamp(request.planEndTime),
                request.remark,
                id);
        return row(maintenances(), "id", id, "维保工单不存在");
    }

    @Transactional
    public Map<String, Object> startMaintenance(Long id) {
        Map<String, Object> record = lockedMaintenance(id);
        if (!"PENDING".equals(record.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有待执行的维保工单可以开始");
        }
        requireDevice(number(record.get("equipmentId")));
        jdbc.update(
                "UPDATE eq_maintenance SET status = 'IN_PROGRESS', " +
                        "actual_start_time = CURRENT_TIMESTAMP(3) WHERE id = ?",
                id);
        syncEquipmentStatus(number(record.get("equipmentId")));
        return row(maintenances(), "id", id, "维保工单不存在");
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
        jdbc.update(
                "UPDATE eq_maintenance SET status = 'COMPLETED', actual_end_time = CURRENT_TIMESTAMP(3), " +
                        "checker = ?, check_time = CURRENT_TIMESTAMP(3), check_result = ?, " +
                        "cost_amount = ?, content = COALESCE(?, content), remark = ? WHERE id = ?",
                checker,
                request.result,
                ErpSupport.decimal(request.costAmount),
                StringUtils.hasText(request.content) ? request.content.trim() : null,
                request.remark,
                id);

        if ("PASS".equals(request.result)) {
            if (downtimeId != null) {
                closeDowntimeForMaintenance(downtimeId);
            }
            jdbc.update(
                    "UPDATE erp_equipment SET last_maintenance_date = CURRENT_DATE WHERE id = ?",
                    equipmentId);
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
                jdbc.update("UPDATE eq_downtime SET status = 'OPEN', ended_at = NULL WHERE id = ?", downtimeId);
            }
            syncEquipmentStatus(equipmentId);
        }
        return row(maintenances(), "id", id, "维保工单不存在");
    }

    @Transactional
    public void cancelMaintenance(Long id) {
        Map<String, Object> record = lockedMaintenance(id);
        if (!"PENDING".equals(record.get("status")) && !"IN_PROGRESS".equals(record.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "当前维保工单不能作废");
        }
        jdbc.update("UPDATE eq_maintenance SET status = 'CANCELLED' WHERE id = ?", id);
        syncEquipmentStatus(number(record.get("equipmentId")));
    }

    public List<Map<String, Object>> spareParts() {
        return jdbc.queryForList(
                "SELECT p.id, p.part_code AS partCode, p.part_name AS partName, p.material_id AS materialId, " +
                        "m.material_code AS materialCode, m.unit_code AS unitCode, " +
                        "m.specification, m.safety_stock AS safetyStock, m.standard_cost AS referencePrice, " +
                        "p.spare_type AS spareType, p.equipment_type AS equipmentType, p.brand, " +
                        "p.supplier_id AS supplierId, s.supplier_name AS supplierName, p.status, p.remark, " +
                        "COALESCE((SELECT SUM(st.quantity) FROM inv_stock st WHERE st.material_id = p.material_id), 0) " +
                        "AS totalStock, CASE WHEN COALESCE((SELECT SUM(st.quantity) FROM inv_stock st " +
                        "WHERE st.material_id = p.material_id), 0) <= m.safety_stock THEN 1 ELSE 0 END AS lowStock " +
                        "FROM eq_spare_part p JOIN erp_material m ON m.id = p.material_id " +
                        "LEFT JOIN erp_supplier s ON s.id = p.supplier_id " +
                        "WHERE p.deleted = 0 ORDER BY p.part_code");
    }

    public List<Map<String, Object>> spareInventory() {
        return jdbc.queryForList(
                "SELECT s.id, p.id AS sparePartId, p.part_code AS partCode, p.part_name AS partName, " +
                        "m.unit_code AS unitCode, s.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "s.location_id AS locationId, COALESCE(l.location_code, '-') AS locationCode, " +
                        "s.batch_no AS batchNo, s.quantity, s.locked_quantity AS lockedQuantity, " +
                        "(s.quantity - s.locked_quantity) AS availableQuantity, s.unit_cost AS unitCost, " +
                        "(s.quantity * s.unit_cost) AS stockAmount, m.safety_stock AS safetyStock, " +
                        "CASE WHEN s.quantity <= m.safety_stock THEN 1 ELSE 0 END AS lowStock, " +
                        "s.received_at AS receivedAt FROM inv_stock s " +
                        "JOIN eq_spare_part p ON p.material_id = s.material_id AND p.deleted = 0 " +
                        "JOIN erp_material m ON m.id = s.material_id AND m.deleted = 0 " +
                        "JOIN erp_warehouse w ON w.id = s.warehouse_id AND w.deleted = 0 " +
                        "LEFT JOIN erp_location l ON l.id = s.location_id " +
                        "WHERE s.quantity > 0 ORDER BY p.part_code, s.warehouse_id, s.location_id, s.received_at");
    }

    @Transactional
    public Map<String, Object> createSparePart(EquipmentDtos.SparePartRequest request) {
        Integer duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eq_spare_part WHERE part_code = ? AND deleted = 0",
                Integer.class,
                request.partCode.trim());
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "备件编码已存在");
        }
        validateSupplier(request.supplierId);
        Long categoryId = optionalId(
                "SELECT id FROM erp_material_category WHERE category_code = 'SPARE_PARTS' AND status = 1");
        Long materialId = insertAndId(
                "INSERT INTO erp_material " +
                        "(material_code, material_name, specification, category_id, material_type, unit_code, " +
                        "standard_cost, sale_price, safety_stock, status, remark) " +
                        "VALUES (?, ?, ?, ?, 'AUXILIARY', ?, ?, 0, ?, ?, ?)",
                request.partCode.trim(),
                request.partName.trim(),
                request.specification,
                categoryId,
                request.unitCode,
                ErpSupport.decimal(request.referencePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status,
                request.remark);
        Long id = insertAndId(
                "INSERT INTO eq_spare_part " +
                        "(part_code, part_name, material_id, spare_type, equipment_type, brand, " +
                        "supplier_id, status, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                request.partCode.trim(),
                request.partName.trim(),
                materialId,
                request.spareType,
                request.equipmentType,
                request.brand,
                request.supplierId,
                request.status == null ? 1 : request.status,
                request.remark);
        return row(spareParts(), "id", id, "备件不存在");
    }

    @Transactional
    public Map<String, Object> updateSparePart(
            Long id,
            EquipmentDtos.SparePartRequest request) {
        Map<String, Object> existing = row(spareParts(), "id", id, "备件不存在");
        Long materialId = number(existing.get("materialId"));
        validateSupplier(request.supplierId);
        jdbc.update(
                "UPDATE erp_material SET material_code = ?, material_name = ?, specification = ?, " +
                        "unit_code = ?, standard_cost = ?, safety_stock = ?, status = ?, remark = ? WHERE id = ?",
                request.partCode.trim(),
                request.partName.trim(),
                request.specification,
                request.unitCode,
                ErpSupport.decimal(request.referencePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status,
                request.remark,
                materialId);
        jdbc.update(
                "UPDATE eq_spare_part SET part_code = ?, part_name = ?, spare_type = ?, equipment_type = ?, " +
                        "brand = ?, supplier_id = ?, status = ?, remark = ? WHERE id = ?",
                request.partCode.trim(),
                request.partName.trim(),
                request.spareType,
                request.equipmentType,
                request.brand,
                request.supplierId,
                request.status == null ? 1 : request.status,
                request.remark,
                id);
        return row(spareParts(), "id", id, "备件不存在");
    }

    public List<Map<String, Object>> spareInbounds() {
        return jdbc.queryForList(
                "SELECT i.id, i.inbound_no AS inboundNo, i.inbound_date AS inboundDate, " +
                        "i.source_type AS sourceType, i.supplier_id AS supplierId, " +
                        "s.supplier_name AS supplierName, i.source_no AS sourceNo, i.status, " +
                        "i.total_amount AS totalAmount, i.posted_at AS postedAt, i.remark, " +
                        "i.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM eq_spare_inbound_item x WHERE x.inbound_id = i.id) AS itemCount " +
                        "FROM eq_spare_inbound i LEFT JOIN erp_supplier s ON s.id = i.supplier_id " +
                        "ORDER BY i.id DESC");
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
            total = total.add(ErpSupport.decimal(item.quantity)
                    .multiply(ErpSupport.decimal(item.unitCost)));
        }
        Long id = insertAndId(
                "INSERT INTO eq_spare_inbound " +
                        "(inbound_no, inbound_date, source_type, supplier_id, source_no, status, " +
                        "total_amount, remark, created_by) VALUES (?, ?, ?, ?, ?, 'DRAFT', ?, ?, ?)",
                number("SPI", "eq_spare_inbound", "inbound_no"),
                request.inboundDate == null || request.inboundDate.trim().isEmpty()
                        ? Date.valueOf(LocalDate.now())
                        : date(request.inboundDate),
                request.sourceType,
                request.supplierId,
                request.sourceNo,
                total,
                request.remark,
                user == null ? 0L : user.userId);
        for (EquipmentDtos.SpareInboundItemRequest item : request.items) {
            Long materialId = spareMaterialId(item.sparePartId);
            jdbc.update(
                    "INSERT INTO eq_spare_inbound_item " +
                            "(inbound_id, spare_part_id, warehouse_id, location_id, quantity, unit_cost, remark) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?)",
                    id,
                    item.sparePartId,
                    item.warehouseId,
                    item.locationId == null ? 0L : item.locationId,
                    item.quantity,
                    ErpSupport.decimal(item.unitCost),
                    item.remark);
            requireMaterial(materialId);
        }
        return row(spareInbounds(), "id", id, "备件入库单不存在");
    }

    @Transactional
    public Map<String, Object> postSpareInbound(Long id, CurrentUser user) {
        Map<String, Object> document = lockedInbound(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以过账");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT i.id, i.spare_part_id AS sparePartId, i.warehouse_id AS warehouseId, " +
                        "i.location_id AS locationId, i.quantity, i.unit_cost AS unitCost, " +
                        "p.material_id AS materialId FROM eq_spare_inbound_item i " +
                        "JOIN eq_spare_part p ON p.id = i.spare_part_id " +
                        "WHERE i.inbound_id = ? ORDER BY i.id",
                id);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "入库明细为空");
        }
        for (Map<String, Object> item : items) {
            requireMaterial(number(item.get("materialId")));
            validateWarehouseLocation(number(item.get("warehouseId")), number(item.get("locationId")));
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
                    user == null ? 0L : user.userId,
                    "设备备件入库");
        }
        jdbc.update(
                "UPDATE eq_spare_inbound SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                user == null ? 0L : user.userId,
                id);
        return row(spareInbounds(), "id", id, "备件入库单不存在");
    }

    @Transactional
    public void cancelSpareInbound(Long id) {
        Map<String, Object> document = lockedInbound(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿入库单可以作废");
        }
        jdbc.update("UPDATE eq_spare_inbound SET status = 'CANCELLED' WHERE id = ?", id);
    }

    public List<Map<String, Object>> spareIssues() {
        return jdbc.queryForList(
                "SELECT i.id, i.issue_no AS issueNo, i.issue_date AS issueDate, " +
                        "i.equipment_id AS equipmentId, e.equipment_code AS equipmentCode, " +
                        "e.equipment_name AS equipmentName, i.maintenance_id AS maintenanceId, " +
                        "m.maintenance_no AS maintenanceNo, i.department_id AS departmentId, " +
                        "o.org_name AS departmentName, i.requester, i.status, " +
                        "i.total_amount AS totalAmount, i.posted_at AS postedAt, i.remark, " +
                        "i.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM eq_spare_issue_item x WHERE x.issue_id = i.id) AS itemCount " +
                        "FROM eq_spare_issue i JOIN erp_equipment e ON e.id = i.equipment_id " +
                        "LEFT JOIN eq_maintenance m ON m.id = i.maintenance_id " +
                        "LEFT JOIN sys_org_unit o ON o.id = i.department_id " +
                        "ORDER BY i.id DESC");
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
            BigDecimal unitCost = currentSpareCost(materialId, item.warehouseId);
            total = total.add(unitCost.multiply(ErpSupport.decimal(item.quantity)));
        }
        Long id = insertAndId(
                "INSERT INTO eq_spare_issue " +
                        "(issue_no, equipment_id, maintenance_id, department_id, issue_date, requester, " +
                        "status, total_amount, remark, created_by) VALUES (?, ?, ?, ?, ?, ?, 'DRAFT', ?, ?, ?)",
                number("SPO", "eq_spare_issue", "issue_no"),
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
                user == null ? 0L : user.userId);
        for (EquipmentDtos.SpareIssueItemRequest item : request.items) {
            Long materialId = spareMaterialId(item.sparePartId);
            BigDecimal unitCost = currentSpareCost(materialId, item.warehouseId);
            jdbc.update(
                    "INSERT INTO eq_spare_issue_item " +
                            "(issue_id, spare_part_id, warehouse_id, quantity, unit_cost, remark) " +
                            "VALUES (?, ?, ?, ?, ?, ?)",
                    id,
                    item.sparePartId,
                    item.warehouseId,
                    item.quantity,
                    unitCost,
                    item.remark);
        }
        return row(spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public Map<String, Object> postSpareIssue(Long id, CurrentUser user) {
        Map<String, Object> document = lockedIssue(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以过账");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT i.id, i.spare_part_id AS sparePartId, i.warehouse_id AS warehouseId, " +
                        "i.quantity, i.unit_cost AS unitCost, p.material_id AS materialId " +
                        "FROM eq_spare_issue_item i JOIN eq_spare_part p ON p.id = i.spare_part_id " +
                        "WHERE i.issue_id = ? ORDER BY i.id",
                id);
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
        jdbc.update(
                "UPDATE eq_spare_issue SET status = 'POSTED', posted_by = ?, " +
                        "posted_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                userId(user),
                id);
        if (document.get("maintenanceId") != null) {
            jdbc.update(
                    "UPDATE eq_maintenance SET cost_amount = cost_amount + ? WHERE id = ?",
                    decimal(document.get("totalAmount")),
                    number(document.get("maintenanceId")));
        }
        return row(spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public Map<String, Object> reverseSpareIssue(Long id, CurrentUser user) {
        Map<String, Object> document = lockedIssue(id);
        if (!"POSTED".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账领用单可以退回");
        }
        List<Map<String, Object>> stockRows = jdbc.queryForList(
                "SELECT material_id AS materialId, warehouse_id AS warehouseId, " +
                        "location_id AS locationId, batch_no AS batchNo, " +
                        "-SUM(quantity_change) AS quantity, MAX(unit_cost) AS unitCost " +
                        "FROM inv_stock_log WHERE biz_type = 'SPARE_OUT' AND biz_id = ? " +
                        "AND quantity_change < 0 " +
                        "GROUP BY material_id, warehouse_id, location_id, batch_no",
                id);
        if (stockRows.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "找不到原领用扣减记录，不能退回");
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
        jdbc.update(
                "UPDATE eq_spare_issue SET status = 'REVERSED' WHERE id = ?",
                id);
        if (document.get("maintenanceId") != null) {
            jdbc.update(
                    "UPDATE eq_maintenance SET cost_amount = GREATEST(cost_amount - ?, 0) WHERE id = ?",
                    decimal(document.get("totalAmount")),
                    number(document.get("maintenanceId")));
        }
        return row(spareIssues(), "id", id, "备件领用单不存在");
    }

    @Transactional
    public void cancelSpareIssue(Long id) {
        Map<String, Object> document = lockedIssue(id);
        if (!"DRAFT".equals(document.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿领用单可以作废");
        }
        jdbc.update("UPDATE eq_spare_issue SET status = 'CANCELLED' WHERE id = ?", id);
    }

    private Map<String, Object> requireDevice(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT e.id, e.equipment_code AS equipmentCode, e.equipment_name AS equipmentName, " +
                        "e.equipment_type AS equipmentType, e.workshop_id AS workshopId, " +
                        "e.line_id AS lineId, e.status " +
                        "FROM erp_equipment e WHERE e.id = ? AND e.status <> 4 FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "设备不存在或已报废");
        }
        return rows.get(0);
    }

    private void validateDeviceReferences(Long workshopId, Long lineId) {
        if (workshopId != null) {
            require(
                    "SELECT id FROM erp_workshop WHERE id = ? AND status = 1",
                    workshopId,
                    "车间不存在或已停用");
        }
        if (lineId != null) {
            if (workshopId == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "选择生产线时必须同时选择车间");
            }
            require(
                    "SELECT id FROM erp_production_line " +
                            "WHERE id = ? AND workshop_id = ? AND status = 1",
                    new Object[] {lineId, workshopId},
                    "生产线不存在、已停用或不属于所选车间");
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
                require(
                        "SELECT id FROM erp_production_line WHERE id = ? AND status = 1",
                        new Object[] {request.lineId},
                        "生产线不存在或已停用");
            } else {
                require(
                        "SELECT id FROM erp_production_line " +
                                "WHERE id = ? AND workshop_id = ? AND status = 1",
                        new Object[] {request.lineId, workshopId},
                        "生产线不存在、已停用或不属于设备所在车间");
            }
        }
        if (request.shiftId != null) {
            require(
                    "SELECT id FROM erp_shift WHERE id = ? AND status = 1",
                    new Object[] {request.shiftId},
                    "班次不存在或已停用");
        }
    }

    private void requireTemplate(Long templateId, String equipmentType) {
        require(
                "SELECT id FROM eq_check_template WHERE id = ? AND equipment_type = ? AND status = 1",
                new Object[] {templateId, equipmentType},
                "点检项目不存在或与设备类型不匹配");
    }

    private Long openDowntime(Long equipmentId) {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM eq_downtime WHERE equipment_id = ? AND status = 'OPEN' " +
                        "ORDER BY id DESC LIMIT 1",
                Long.class,
                equipmentId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Long activeMaintenance(Long downtimeId) {
        if (downtimeId == null) {
            return null;
        }
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM eq_maintenance WHERE downtime_id = ? " +
                        "AND status IN ('PENDING','IN_PROGRESS') ORDER BY id DESC LIMIT 1",
                Long.class,
                downtimeId);
        return rows.isEmpty() ? null : rows.get(0);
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
        return insertAndId(
                "INSERT INTO eq_downtime " +
                        "(downtime_no, equipment_id, line_id, shift_id, downtime_type, started_at, " +
                        "reason, handler, status, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'OPEN', ?)",
                number("DOWN", "eq_downtime", "downtime_no"),
                equipmentId,
                lineId,
                request == null ? null : request.shiftId,
                downtimeType,
                startedAt,
                reason,
                handler,
                user == null ? 0L : user.userId);
    }

    private Long createMaintenanceRecord(
            Long equipmentId,
            Long downtimeId,
            String maintenanceType,
            String content,
            String maintainer,
            CurrentUser user) {
        return insertAndId(
                "INSERT INTO eq_maintenance " +
                        "(maintenance_no, equipment_id, downtime_id, maintenance_type, " +
                        "plan_start_time, content, maintainer, status, created_by) " +
                        "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP(3), ?, ?, 'PENDING', ?)",
                number("MT", "eq_maintenance", "maintenance_no"),
                equipmentId,
                downtimeId,
                maintenanceType,
                content,
                maintainer,
                user == null ? 0L : user.userId);
    }

    private void closeDowntimeForMaintenance(Long id) {
        jdbc.update(
                "UPDATE eq_downtime SET ended_at = CURRENT_TIMESTAMP(3), " +
                        "duration_minutes = GREATEST(TIMESTAMPDIFF(MINUTE, started_at, CURRENT_TIMESTAMP), 0), " +
                        "status = 'CLOSED' WHERE id = ? AND status = 'OPEN'",
                id);
    }

    private void syncEquipmentStatus(Long equipmentId) {
        jdbc.update(
                "UPDATE erp_equipment e SET e.status = CASE " +
                        "WHEN e.status = 4 THEN 4 " +
                        "WHEN EXISTS (SELECT 1 FROM eq_downtime d " +
                        "WHERE d.equipment_id = e.id AND d.status = 'OPEN') THEN 3 " +
                        "WHEN EXISTS (SELECT 1 FROM eq_maintenance m " +
                        "WHERE m.equipment_id = e.id AND m.status IN ('PENDING','IN_PROGRESS')) THEN 2 " +
                        "ELSE 1 END WHERE e.id = ?",
                equipmentId);
    }

    private Map<String, Object> lockedDowntime(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, equipment_id AS equipmentId, status FROM eq_downtime WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "停机记录不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockedMaintenance(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, equipment_id AS equipmentId, downtime_id AS downtimeId, status " +
                        "FROM eq_maintenance WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "维保工单不存在");
        }
        return rows.get(0);
    }

    private void validateSupplier(Long id) {
        if (id == null) {
            return;
        }
        require(
                "SELECT id FROM erp_supplier WHERE id = ? AND deleted = 0",
                id,
                "供应商不存在");
    }

    private Long spareMaterialId(Long sparePartId) {
        List<Long> rows = jdbc.queryForList(
                "SELECT material_id FROM eq_spare_part WHERE id = ? AND deleted = 0 AND status = 1",
                Long.class,
                sparePartId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "备件不存在或已停用");
        }
        return rows.get(0);
    }

    private void requireSparePart(Long id) {
        spareMaterialId(id);
    }

    private void requireMaterial(Long id) {
        require(
                "SELECT id FROM erp_material WHERE id = ? AND deleted = 0 AND status = 1",
                id,
                "备件物料不存在或已停用");
    }

    private void validateWarehouseLocation(Long warehouseId, Long locationId) {
        require(
                "SELECT id FROM erp_warehouse WHERE id = ? AND deleted = 0 AND status = 1",
                warehouseId,
                "仓库不存在或已停用");
        if (locationId != null && locationId > 0) {
            require(
                    "SELECT id FROM erp_location WHERE id = ? AND warehouse_id = ? AND status = 1",
                    new Object[] {locationId, warehouseId},
                    "库位不存在或不属于所选仓库");
        }
    }

    private BigDecimal currentSpareCost(Long materialId, Long warehouseId) {
        List<BigDecimal> rows = jdbc.query(
                "SELECT COALESCE(SUM(quantity * unit_cost) / NULLIF(SUM(quantity), 0), 0) " +
                        "FROM inv_stock WHERE material_id = ? AND warehouse_id = ? AND quantity > 0",
                (rs, rowNum) -> rs.getBigDecimal(1),
                materialId,
                warehouseId);
        BigDecimal value = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0);
        if (value != null && value.compareTo(BigDecimal.ZERO) > 0) {
            return value;
        }
        BigDecimal standard = jdbc.queryForObject(
                "SELECT standard_cost FROM erp_material WHERE id = ?",
                BigDecimal.class,
                materialId);
        return ErpSupport.decimal(standard);
    }

    private void validateMaintenance(Long maintenanceId, Long equipmentId) {
        if (maintenanceId == null) {
            return;
        }
        require(
                "SELECT id FROM eq_maintenance WHERE id = ? AND equipment_id = ? " +
                        "AND status IN ('PENDING','IN_PROGRESS','COMPLETED')",
                new Object[] {maintenanceId, equipmentId},
                "维保工单不存在、已作废或与设备不匹配");
    }

    private void validateDepartment(Long departmentId) {
        if (departmentId == null) {
            return;
        }
        require(
                "SELECT id FROM sys_org_unit WHERE id = ? AND deleted = 0 AND status = 1",
                departmentId,
                "部门不存在或已停用");
    }

    private Map<String, Object> lockedInbound(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, inbound_no AS inboundNo, status FROM eq_spare_inbound " +
                        "WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "备件入库单不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockedIssue(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, issue_no AS issueNo, maintenance_id AS maintenanceId, " +
                        "total_amount AS totalAmount, status FROM eq_spare_issue WHERE id = ? FOR UPDATE",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "备件领用单不存在");
        }
        return rows.get(0);
    }

    private void require(String sql, Object value, String message) {
        require(sql, new Object[] {value}, message);
    }

    private void require(String sql, Object[] values, String message) {
        if (jdbc.queryForList(sql, values).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private Long optionalId(String sql) {
        List<Long> rows = jdbc.queryForList(sql, Long.class);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Long insertAndId(String sql, Object... args) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement =
                    connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
        }
        return key.longValue();
    }

    private String number(String prefix, String table, String column) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String value = prefix + "-"
                    + LocalDateTime.now().format(NUMBER_TIME)
                    + "-"
                    + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
            Integer exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                    Integer.class,
                    value);
            if (exists == null || exists == 0) {
                return value;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "业务编号生成冲突，请重试");
    }

    private Date date(String value) {
        if (!StringUtils.hasText(value)) {
            return Date.valueOf(LocalDate.now());
        }
        try {
            return Date.valueOf(LocalDate.parse(value.trim()));
        } catch (RuntimeException error) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "时间格式应为 yyyy-MM-dd HH:mm:ss");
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

    private Integer count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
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
