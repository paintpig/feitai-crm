package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.EquipmentDtos;
import com.feitai.crm.model.equipment.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.http.HttpStatus;

@Mapper
public interface EquipmentMapper {

    DateTimeFormatter NUMBER_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    EquipmentSummary summary();

    default EquipmentReferences references() {
        return new EquipmentReferences(
                workshopReferences(),
                lineReferences(),
                shiftReferences(),
                warehouseReferences(),
                locationReferences(),
                departmentReferences(),
                supplierReferences(),
                equipmentOptions(),
                sparePartOptions(),
                attentionDevices(),
                openDowntimeOptions(),
                maintenanceOptions());
    }

    default Long insertDevice(
            EquipmentDtos.DeviceRequest request,
            Date purchaseDate,
            int maintenanceCycleDays,
            int status) {
        DeviceInsert insert = DeviceInsert.builder()
                .equipmentCode(request.equipmentCode.trim())
                .equipmentName(request.equipmentName.trim())
                .equipmentType(request.equipmentType)
                .specification(request.specification)
                .manufacturer(request.manufacturer)
                .purchaseDate(purchaseDate)
                .maintenanceCycleDays(maintenanceCycleDays)
                .managerName(request.managerName)
                .remark(request.remark)
                .workshopId(request.workshopId)
                .lineId(request.lineId)
                .status(status)
                .build();
        insertDeviceRow(insert);
        return generatedId(insert.getId());
    }

    default Long insertRecord(
            Long equipmentId,
            Date month,
            String checker,
            String remark,
            Long userId) {
        CheckRecordInsert insert = CheckRecordInsert.builder()
                .checkNo(nextNumber("CHECK", "eq_check_record", "check_no"))
                .equipmentId(equipmentId)
                .month(month)
                .checker(checker)
                .remark(remark)
                .userId(userId)
                .build();
        insertRecordRow(insert);
        return generatedId(insert.getId());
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
        DowntimeInsert insert = DowntimeInsert.builder()
                .downtimeNo(nextNumber("DOWN", "eq_downtime", "downtime_no"))
                .equipmentId(equipmentId)
                .lineId(lineId)
                .shiftId(shiftId)
                .downtimeType(downtimeType)
                .startedAt(startedAt)
                .reason(reason)
                .handler(handler)
                .userId(userId)
                .build();
        insertDowntimeRow(insert);
        return generatedId(insert.getId());
    }

    default Long insertMaintenance(
            Long equipmentId,
            Long downtimeId,
            String maintenanceType,
            String content,
            String maintainer,
            Long userId) {
        MaintenanceInsert insert = MaintenanceInsert.builder()
                .maintenanceNo(nextNumber("MT", "eq_maintenance", "maintenance_no"))
                .equipmentId(equipmentId)
                .downtimeId(downtimeId)
                .maintenanceType(maintenanceType)
                .content(content)
                .maintainer(maintainer)
                .userId(userId)
                .build();
        insertMaintenanceRow(insert);
        return generatedId(insert.getId());
    }

    default Long insertMaterial(
            EquipmentDtos.SparePartRequest request,
            Long categoryId,
            BigDecimal referencePrice,
            BigDecimal safetyStock,
            int status) {
        MaterialInsert insert = MaterialInsert.builder()
                .materialCode(request.partCode.trim())
                .materialName(request.partName.trim())
                .specification(request.specification)
                .categoryId(categoryId)
                .unitCode(request.unitCode)
                .referencePrice(referencePrice)
                .safetyStock(safetyStock)
                .status(status)
                .remark(request.remark)
                .build();
        insertMaterialRow(insert);
        syncMaterialCompatibility(generatedId(insert.getId()));
        return generatedId(insert.getId());
    }

    default Long insertSparePart(
            EquipmentDtos.SparePartRequest request,
            Long materialId,
            int status) {
        SparePartInsert insert = SparePartInsert.builder()
                .partCode(request.partCode.trim())
                .partName(request.partName.trim())
                .materialId(materialId)
                .spareType(request.spareType)
                .equipmentType(request.equipmentType)
                .brand(request.brand)
                .supplierId(request.supplierId)
                .status(status)
                .remark(request.remark)
                .build();
        insertSparePartRow(insert);
        return generatedId(insert.getId());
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
        SpareInboundInsert insert = SpareInboundInsert.builder()
                .inboundNo(nextNumber("SPI", "eq_spare_inbound", "inbound_no"))
                .inboundDate(inboundDate)
                .sourceType(sourceType)
                .supplierId(supplierId)
                .sourceNo(sourceNo)
                .totalAmount(totalAmount)
                .remark(remark)
                .userId(userId)
                .build();
        insertInboundRow(insert);
        return generatedId(insert.getId());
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
        SpareIssueInsert insert = SpareIssueInsert.builder()
                .issueNo(nextNumber("SPO", "eq_spare_issue", "issue_no"))
                .equipmentId(equipmentId)
                .maintenanceId(maintenanceId)
                .departmentId(departmentId)
                .issueDate(issueDate)
                .requester(requester)
                .totalAmount(totalAmount)
                .remark(remark)
                .userId(userId)
                .build();
        insertIssueRow(insert);
        return generatedId(insert.getId());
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

    static Long generatedId(Long value) {
        if (value != null) {
            return value;
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
    }

    Integer countBusinessNumber(
            @Param("table") String table,
            @Param("column") String column,
            @Param("value") String value);

    List<WorkshopReference> workshopReferences();

    List<ProductionLineReference> lineReferences();

    List<ShiftReference> shiftReferences();

    List<WarehouseReference> warehouseReferences();

    List<LocationReference> locationReferences();

    List<DepartmentReference> departmentReferences();

    List<SupplierReference> supplierReferences();

    List<EquipmentOption> equipmentOptions();

    List<SparePartOption> sparePartOptions();

    List<EquipmentDevice> attentionDevices();

    List<DowntimeOption> openDowntimeOptions();

    List<MaintenanceOption> maintenanceOptions();

    int countDevices(@Param("keyword") String keyword);

    List<EquipmentDevice> devices(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    EquipmentDevice deviceDetail(@Param("id") Long id);

    String equipmentType(@Param("equipmentId") Long equipmentId);

    int insertDeviceRow(DeviceInsert params);

    int updateDevice(
            @Param("id") Long id,
            @Param("request") EquipmentDtos.DeviceRequest request,
            @Param("purchaseDate") Date purchaseDate,
            @Param("maintenanceCycleDays") int maintenanceCycleDays,
            @Param("status") int status);

    EquipmentDevice lockedDevice(@Param("id") Long id);

    boolean workshopExists(@Param("workshopId") Long workshopId);

    boolean lineExists(@Param("lineId") Long lineId);

    boolean lineBelongsToWorkshop(
            @Param("lineId") Long lineId,
            @Param("workshopId") Long workshopId);

    boolean shiftExists(@Param("shiftId") Long shiftId);

    boolean supplierExists(@Param("supplierId") Long supplierId);

    boolean departmentExists(@Param("departmentId") Long departmentId);

    int markLastMaintenanceDate(@Param("equipmentId") Long equipmentId);

    List<CheckTemplate> templatesByType(@Param("equipmentType") String equipmentType);

    int countChecks(@Param("keyword") String keyword);

    List<CheckRecord> checks(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    CheckRecord checkDetail(@Param("id") Long id);

    CheckRecord lockedRecord(
            @Param("equipmentId") Long equipmentId,
            @Param("month") Date month);

    int insertRecordRow(CheckRecordInsert params);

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

    int countDowntimes(@Param("keyword") String keyword);

    List<DowntimeRecord> downtimes(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    DowntimeRecord downtimeDetail(@Param("id") Long id);

    int countMaintenances(@Param("keyword") String keyword);

    List<MaintenanceRecord> maintenances(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    MaintenanceRecord maintenanceDetail(@Param("id") Long id);

    Long openDowntime(@Param("equipmentId") Long equipmentId);

    Long activeMaintenance(@Param("downtimeId") Long downtimeId);

    int insertDowntimeRow(DowntimeInsert params);

    int insertMaintenanceRow(MaintenanceInsert params);

    DowntimeRecord lockedDowntime(@Param("id") Long id);

    MaintenanceRecord lockedMaintenance(@Param("id") Long id);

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

    int countSpareParts(@Param("keyword") String keyword);

    List<SparePart> spareParts(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    SparePart sparePartDetail(@Param("id") Long id);

    int countSpareInventory(@Param("keyword") String keyword);

    List<SpareInventoryLine> spareInventory(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    int countSpareInbounds(@Param("keyword") String keyword);

    List<SpareInbound> spareInbounds(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    SpareInbound spareInboundDetail(@Param("id") Long id);

    int countSpareIssues(@Param("keyword") String keyword);

    List<SpareIssue> spareIssues(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    SpareIssue spareIssueDetail(@Param("id") Long id);

    int sparePartCodeCount(@Param("partCode") String partCode);

    Long sparePartCategoryId();

    int insertMaterialRow(MaterialInsert params);

    int syncMaterialCompatibility(@Param("id") Long id);

    int insertSparePartRow(SparePartInsert params);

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

    int insertInboundRow(SpareInboundInsert params);

    int insertInboundItem(
            @Param("inboundId") Long inboundId,
            @Param("sparePartId") Long sparePartId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    List<InboundItem> inboundItems(@Param("inboundId") Long inboundId);

    SpareInbound lockedInbound(@Param("id") Long id);

    int markInboundPosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelInbound(@Param("id") Long id);

    int insertIssueRow(SpareIssueInsert params);

    int insertIssueItem(
            @Param("issueId") Long issueId,
            @Param("sparePartId") Long sparePartId,
            @Param("warehouseId") Long warehouseId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    List<IssueItem> issueItems(@Param("issueId") Long issueId);

    SpareIssue lockedIssue(@Param("id") Long id);

    int markIssuePosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int markIssueReversed(@Param("id") Long id);

    int cancelIssue(@Param("id") Long id);

    List<IssueStockRow> issueStockRows(@Param("issueId") Long issueId);
}
