package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.EquipmentDtos;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.http.HttpStatus;

@Mapper
public interface EquipmentMapper {

    DateTimeFormatter NUMBER_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    default Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalDevices", countTotalDevices());
        result.put("normalDevices", countNormalDevices());
        result.put("maintenanceDevices", countMaintenanceDevices());
        result.put("stoppedDevices", countStoppedDevices());
        result.put("openDowntime", countOpenDowntime());
        result.put("pendingMaintenance", countPendingMaintenance());
        result.put("overdueMaintenance", countOverdueMaintenance());
        result.put("lowSpareParts", countLowSpareParts());
        result.put("downtimeMinutesMonth", countDowntimeMinutesMonth());
        result.put("checkNgCountMonth", countCheckNgCountMonth());
        return result;
    }

    default Map<String, Object> references() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("workshops", workshopReferences());
        result.put("lines", lineReferences());
        result.put("shifts", shiftReferences());
        result.put("warehouses", warehouseReferences());
        result.put("locations", locationReferences());
        result.put("departments", departmentReferences());
        result.put("suppliers", supplierReferences());
        return result;
    }

    default Long insertDevice(
            EquipmentDtos.DeviceRequest request,
            Date purchaseDate,
            int maintenanceCycleDays,
            int status) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("equipmentCode", request.equipmentCode.trim());
        params.put("equipmentName", request.equipmentName.trim());
        params.put("equipmentType", request.equipmentType);
        params.put("specification", request.specification);
        params.put("manufacturer", request.manufacturer);
        params.put("purchaseDate", purchaseDate);
        params.put("maintenanceCycleDays", maintenanceCycleDays);
        params.put("managerName", request.managerName);
        params.put("remark", request.remark);
        params.put("workshopId", request.workshopId);
        params.put("lineId", request.lineId);
        params.put("status", status);
        insertDeviceRow(params);
        return generatedId(params);
    }

    default Long insertRecord(
            Long equipmentId,
            Date month,
            String checker,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("checkNo", nextNumber("CHECK", "eq_check_record", "check_no"));
        params.put("equipmentId", equipmentId);
        params.put("month", month);
        params.put("checker", checker);
        params.put("remark", remark);
        params.put("userId", userId);
        insertRecordRow(params);
        return generatedId(params);
    }

    default Long insertDowntime(
            Long equipmentId,
            Long lineId,
            Long shiftId,
            String downtimeType,
            Timestamp startedAt,
            String reason,
            String handler,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("downtimeNo", nextNumber("DOWN", "eq_downtime", "downtime_no"));
        params.put("equipmentId", equipmentId);
        params.put("lineId", lineId);
        params.put("shiftId", shiftId);
        params.put("downtimeType", downtimeType);
        params.put("startedAt", startedAt);
        params.put("reason", reason);
        params.put("handler", handler);
        params.put("userId", userId);
        insertDowntimeRow(params);
        return generatedId(params);
    }

    default Long insertMaintenance(
            Long equipmentId,
            Long downtimeId,
            String maintenanceType,
            String content,
            String maintainer,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("maintenanceNo", nextNumber("MT", "eq_maintenance", "maintenance_no"));
        params.put("equipmentId", equipmentId);
        params.put("downtimeId", downtimeId);
        params.put("maintenanceType", maintenanceType);
        params.put("content", content);
        params.put("maintainer", maintainer);
        params.put("userId", userId);
        insertMaintenanceRow(params);
        return generatedId(params);
    }

    default Long insertMaterial(
            EquipmentDtos.SparePartRequest request,
            Long categoryId,
            BigDecimal referencePrice,
            BigDecimal safetyStock,
            int status) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("materialCode", request.partCode.trim());
        params.put("materialName", request.partName.trim());
        params.put("specification", request.specification);
        params.put("categoryId", categoryId);
        params.put("unitCode", request.unitCode);
        params.put("referencePrice", referencePrice);
        params.put("safetyStock", safetyStock);
        params.put("status", status);
        params.put("remark", request.remark);
        insertMaterialRow(params);
        return generatedId(params);
    }

    default Long insertSparePart(
            EquipmentDtos.SparePartRequest request,
            Long materialId,
            int status) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("partCode", request.partCode.trim());
        params.put("partName", request.partName.trim());
        params.put("materialId", materialId);
        params.put("spareType", request.spareType);
        params.put("equipmentType", request.equipmentType);
        params.put("brand", request.brand);
        params.put("supplierId", request.supplierId);
        params.put("status", status);
        params.put("remark", request.remark);
        insertSparePartRow(params);
        return generatedId(params);
    }

    default BigDecimal currentSpareCost(Long materialId, Long warehouseId) {
        BigDecimal value = aggregateSpareCost(materialId, warehouseId);
        if (value != null && value.compareTo(BigDecimal.ZERO) > 0) {
            return value;
        }
        BigDecimal standard = materialStandardCost(materialId);
        return standard == null ? BigDecimal.ZERO : standard;
    }

    default Long insertInbound(
            Date inboundDate,
            String sourceType,
            Long supplierId,
            String sourceNo,
            BigDecimal totalAmount,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("inboundNo", nextNumber("SPI", "eq_spare_inbound", "inbound_no"));
        params.put("inboundDate", inboundDate);
        params.put("sourceType", sourceType);
        params.put("supplierId", supplierId);
        params.put("sourceNo", sourceNo);
        params.put("totalAmount", totalAmount);
        params.put("remark", remark);
        params.put("userId", userId);
        insertInboundRow(params);
        return generatedId(params);
    }

    default Long insertIssue(
            Long equipmentId,
            Long maintenanceId,
            Long departmentId,
            Date issueDate,
            String requester,
            BigDecimal totalAmount,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("issueNo", nextNumber("SPO", "eq_spare_issue", "issue_no"));
        params.put("equipmentId", equipmentId);
        params.put("maintenanceId", maintenanceId);
        params.put("departmentId", departmentId);
        params.put("issueDate", issueDate);
        params.put("requester", requester);
        params.put("totalAmount", totalAmount);
        params.put("remark", remark);
        params.put("userId", userId);
        insertIssueRow(params);
        return generatedId(params);
    }

    default String nextNumber(String prefix, String table, String column) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String value = prefix + "-"
                    + LocalDateTime.now().format(NUMBER_TIME)
                    + "-"
                    + UUID.randomUUID().toString().replace("-", "")
                            .substring(0, 6).toUpperCase();
            Integer count = countBusinessNumber(table, column, value);
            if (count == null || count == 0) {
                return value;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "业务编号生成冲突，请重试");
    }

    static Long generatedId(Map<String, Object> params) {
        Object value = params.get("id");
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
    }

    Integer countBusinessNumber(
            @Param("table") String table,
            @Param("column") String column,
            @Param("value") String value);

    int countTotalDevices();

    int countNormalDevices();

    int countMaintenanceDevices();

    int countStoppedDevices();

    int countOpenDowntime();

    int countPendingMaintenance();

    int countOverdueMaintenance();

    int countLowSpareParts();

    long countDowntimeMinutesMonth();

    int countCheckNgCountMonth();

    List<Map<String, Object>> workshopReferences();

    List<Map<String, Object>> lineReferences();

    List<Map<String, Object>> shiftReferences();

    List<Map<String, Object>> warehouseReferences();

    List<Map<String, Object>> locationReferences();

    List<Map<String, Object>> departmentReferences();

    List<Map<String, Object>> supplierReferences();

    List<Map<String, Object>> devices();

    String equipmentType(@Param("equipmentId") Long equipmentId);

    int insertDeviceRow(Map<String, Object> params);

    int updateDevice(
            @Param("id") Long id,
            @Param("request") EquipmentDtos.DeviceRequest request,
            @Param("purchaseDate") Date purchaseDate,
            @Param("maintenanceCycleDays") int maintenanceCycleDays,
            @Param("status") int status);

    Map<String, Object> lockedDevice(@Param("id") Long id);

    boolean workshopExists(@Param("workshopId") Long workshopId);

    boolean lineExists(@Param("lineId") Long lineId);

    boolean lineBelongsToWorkshop(
            @Param("lineId") Long lineId,
            @Param("workshopId") Long workshopId);

    boolean shiftExists(@Param("shiftId") Long shiftId);

    boolean supplierExists(@Param("supplierId") Long supplierId);

    boolean departmentExists(@Param("departmentId") Long departmentId);

    int markLastMaintenanceDate(@Param("equipmentId") Long equipmentId);

    List<Map<String, Object>> templatesByType(@Param("equipmentType") String equipmentType);

    List<Map<String, Object>> checks();

    Map<String, Object> lockedRecord(
            @Param("equipmentId") Long equipmentId,
            @Param("month") Date month);

    int insertRecordRow(Map<String, Object> params);

    int updateRecord(
            @Param("recordId") Long recordId,
            @Param("checker") String checker,
            @Param("remark") String remark);

    Integer linkedOrderCount(
            @Param("recordId") Long recordId,
            @Param("checkDate") Date checkDate);

    int deleteItems(
            @Param("recordId") Long recordId,
            @Param("checkDate") Date checkDate);

    boolean templateExists(
            @Param("templateId") Long templateId,
            @Param("equipmentType") String equipmentType);

    int insertItem(
            @Param("recordId") Long recordId,
            @Param("equipmentId") Long equipmentId,
            @Param("templateId") Long templateId,
            @Param("checkDate") Date checkDate,
            @Param("result") String result,
            @Param("abnormalDescription") String abnormalDescription,
            @Param("downtimeId") Long downtimeId,
            @Param("maintenanceId") Long maintenanceId,
            @Param("checker") String checker);

    List<Map<String, Object>> downtimes();

    List<Map<String, Object>> maintenances();

    Long openDowntime(@Param("equipmentId") Long equipmentId);

    Long activeMaintenance(@Param("downtimeId") Long downtimeId);

    int insertDowntimeRow(Map<String, Object> params);

    int insertMaintenanceRow(Map<String, Object> params);

    Map<String, Object> lockedDowntime(@Param("id") Long id);

    Map<String, Object> lockedMaintenance(@Param("id") Long id);

    int setMaintenancePlan(
            @Param("id") Long id,
            @Param("planStartTime") Timestamp planStartTime,
            @Param("planEndTime") Timestamp planEndTime,
            @Param("remark") String remark);

    int startMaintenance(@Param("id") Long id);

    int completeMaintenance(
            @Param("id") Long id,
            @Param("checker") String checker,
            @Param("result") String result,
            @Param("costAmount") BigDecimal costAmount,
            @Param("content") String content,
            @Param("remark") String remark);

    int cancelMaintenance(@Param("id") Long id);

    int closeDowntime(@Param("id") Long id);

    int cancelDowntime(@Param("id") Long id);

    int closeDowntimeForMaintenance(@Param("id") Long id);

    int reopenDowntime(@Param("id") Long id);

    int syncEquipmentStatus(@Param("equipmentId") Long equipmentId);

    int openDowntimeCount(@Param("equipmentId") Long equipmentId);

    int activeMaintenanceCount(@Param("equipmentId") Long equipmentId);

    boolean maintenanceCanBeIssued(
            @Param("maintenanceId") Long maintenanceId,
            @Param("equipmentId") Long equipmentId);

    int addMaintenanceCost(
            @Param("maintenanceId") Long maintenanceId,
            @Param("amount") BigDecimal amount);

    int subtractMaintenanceCost(
            @Param("maintenanceId") Long maintenanceId,
            @Param("amount") BigDecimal amount);

    List<Map<String, Object>> spareParts();

    List<Map<String, Object>> spareInventory();

    List<Map<String, Object>> spareInbounds();

    List<Map<String, Object>> spareIssues();

    int sparePartCodeCount(@Param("partCode") String partCode);

    Long sparePartCategoryId();

    int insertMaterialRow(Map<String, Object> params);

    int insertSparePartRow(Map<String, Object> params);

    int updateMaterial(
            @Param("materialId") Long materialId,
            @Param("request") EquipmentDtos.SparePartRequest request,
            @Param("referencePrice") BigDecimal referencePrice,
            @Param("safetyStock") BigDecimal safetyStock,
            @Param("status") int status);

    int updateSparePart(
            @Param("id") Long id,
            @Param("request") EquipmentDtos.SparePartRequest request,
            @Param("status") int status);

    Long spareMaterialId(@Param("sparePartId") Long sparePartId);

    boolean materialExists(@Param("materialId") Long materialId);

    boolean warehouseExists(@Param("warehouseId") Long warehouseId);

    boolean locationBelongsToWarehouse(
            @Param("locationId") Long locationId,
            @Param("warehouseId") Long warehouseId);

    BigDecimal aggregateSpareCost(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId);

    BigDecimal materialStandardCost(@Param("materialId") Long materialId);

    int insertInboundRow(Map<String, Object> params);

    int insertInboundItem(
            @Param("inboundId") Long inboundId,
            @Param("sparePartId") Long sparePartId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    List<Map<String, Object>> inboundItems(@Param("inboundId") Long inboundId);

    Map<String, Object> lockedInbound(@Param("id") Long id);

    int markInboundPosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelInbound(@Param("id") Long id);

    int insertIssueRow(Map<String, Object> params);

    int insertIssueItem(
            @Param("issueId") Long issueId,
            @Param("sparePartId") Long sparePartId,
            @Param("warehouseId") Long warehouseId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    List<Map<String, Object>> issueItems(@Param("issueId") Long issueId);

    Map<String, Object> lockedIssue(@Param("id") Long id);

    int markIssuePosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int markIssueReversed(@Param("id") Long id);

    int cancelIssue(@Param("id") Long id);

    List<Map<String, Object>> issueStockRows(@Param("issueId") Long issueId);
}
