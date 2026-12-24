package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.inventory.InventoryUnitTotal;
import com.feitai.crm.model.warehouse.WarehouseAdjustment;
import com.feitai.crm.model.warehouse.WarehouseAdjustmentItem;
import com.feitai.crm.model.warehouse.WarehouseBalance;
import com.feitai.crm.model.warehouse.WarehouseBalanceOption;
import com.feitai.crm.model.warehouse.WarehouseCheck;
import com.feitai.crm.model.warehouse.WarehouseCheckDetail;
import com.feitai.crm.model.warehouse.WarehouseCheckItem;
import com.feitai.crm.model.warehouse.WarehouseCheckStock;
import com.feitai.crm.model.warehouse.WarehouseCheckUnitTotal;
import com.feitai.crm.model.warehouse.WarehouseFreeze;
import com.feitai.crm.model.warehouse.WarehouseLocation;
import com.feitai.crm.model.warehouse.WarehouseOtherIo;
import com.feitai.crm.model.warehouse.WarehouseOtherIoItem;
import com.feitai.crm.model.warehouse.WarehouseStockRow;
import com.feitai.crm.model.warehouse.WarehouseSummary;
import com.feitai.crm.model.warehouse.WarehouseTransfer;
import com.feitai.crm.model.warehouse.WarehouseTransferItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.http.HttpStatus;

@Mapper
public interface WarehouseMapper {

    WarehouseSummary summary();

    List<InventoryUnitTotal> unitTotals();

    long countBalances(@Param("keyword") String keyword);

    List<WarehouseBalance> balances(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    List<WarehouseBalanceOption> balanceOptions(@Param("keyword") String keyword);

    List<WarehouseLocation> locations();

    int locationCodeCount(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode);

    default Long insertLocation(ErpDtos.WarehouseLocationRequest request) {
        WarehouseLocation params = WarehouseLocation.builder()
                .warehouseId(request.warehouseId)
                .locationCode(request.locationCode)
                .locationName(request.locationName)
                .zoneCode(request.zoneCode)
                .aisleNo(request.aisleNo)
                .rackNo(request.rackNo)
                .levelNo(request.levelNo)
                .binNo(request.binNo)
                .temperatureMin(request.temperatureMin)
                .temperatureMax(request.temperatureMax)
                .humidityMin(request.humidityMin)
                .humidityMax(request.humidityMax)
                .controlLevel(request.controlLevel)
                .hazardousFlag(Boolean.TRUE.equals(request.hazardousFlag) ? 1 : 0)
                .isolationFlag(Boolean.TRUE.equals(request.isolationFlag) ? 1 : 0)
                .lockRequiredFlag(Boolean.TRUE.equals(request.lockRequiredFlag) ? 1 : 0)
                .capacityQuantity(request.capacityQuantity)
                .inventoryCycle(request.inventoryCycle)
                .status(request.status == null ? 1 : request.status)
                .build();
        insertLocationRow(params);
        return generatedId(params.getId());
    }

    int insertLocationRow(WarehouseLocation params);

    Long locationWarehouseId(@Param("id") Long id);

    int locationStockCount(@Param("id") Long id);

    int locationCodeCountExcluding(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode,
            @Param("id") Long id);

    default int updateLocation(
            Long id,
            ErpDtos.WarehouseLocationRequest request) {
        WarehouseLocation params = WarehouseLocation.builder()
                .id(id)
                .warehouseId(request.warehouseId)
                .locationCode(request.locationCode)
                .locationName(request.locationName)
                .zoneCode(request.zoneCode)
                .aisleNo(request.aisleNo)
                .rackNo(request.rackNo)
                .levelNo(request.levelNo)
                .binNo(request.binNo)
                .temperatureMin(request.temperatureMin)
                .temperatureMax(request.temperatureMax)
                .humidityMin(request.humidityMin)
                .humidityMax(request.humidityMax)
                .controlLevel(request.controlLevel)
                .hazardousFlag(Boolean.TRUE.equals(request.hazardousFlag) ? 1 : 0)
                .isolationFlag(Boolean.TRUE.equals(request.isolationFlag) ? 1 : 0)
                .lockRequiredFlag(Boolean.TRUE.equals(request.lockRequiredFlag) ? 1 : 0)
                .capacityQuantity(request.capacityQuantity)
                .inventoryCycle(request.inventoryCycle)
                .status(request.status == null ? 1 : request.status)
                .build();
        return updateLocationRow(params);
    }

    int updateLocationRow(WarehouseLocation params);

    long countFreezes(@Param("keyword") String keyword);

    List<WarehouseFreeze> freezes(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    WarehouseFreeze freezeById(@Param("id") Long id);

    int increaseLockedQuantity(
            @Param("stockId") Long stockId,
            @Param("quantity") BigDecimal quantity);

    default Long insertFreeze(
            String freezeNo,
            Long stockId,
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            String freezeType,
            BigDecimal quantity,
            String sourceNo,
            Long sourceLineId,
            String remark,
            Long userId) {
        WarehouseFreeze params = WarehouseFreeze.builder()
                .freezeNo(freezeNo)
                .stockId(stockId)
                .materialId(materialId)
                .warehouseId(warehouseId)
                .locationId(locationId)
                .batchNo(batchNo)
                .freezeType(freezeType)
                .quantity(quantity)
                .sourceNo(sourceNo)
                .sourceLineId(sourceLineId)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertFreezeRow(params);
        return generatedId(params.getId());
    }

    int insertFreezeRow(WarehouseFreeze params);

    WarehouseFreeze lockedFreeze(@Param("id") Long id);

    int decreaseLockedQuantity(
            @Param("stockId") Long stockId,
            @Param("quantity") BigDecimal quantity);

    int decreaseStockQuantity(
            @Param("stockId") Long stockId,
            @Param("quantity") BigDecimal quantity);

    int updateFreeze(
            @Param("id") Long id,
            @Param("remainingQuantity") BigDecimal remainingQuantity,
            @Param("status") String status,
            @Param("releasedAt") Timestamp releasedAt,
            @Param("releasedBy") Long releasedBy);

    List<WarehouseFreeze> activeQualityHoldsForUpdate(
            @Param("freezeType") String freezeType,
            @Param("sourceNo") String sourceNo,
            @Param("sourceLineId") Long sourceLineId);

    int updateFreezeType(
            @Param("id") Long id,
            @Param("freezeType") String freezeType);

    long countTransfers(@Param("keyword") String keyword);

    List<WarehouseTransfer> transfers(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    WarehouseTransfer transferById(@Param("id") Long id);

    default Long insertTransfer(
            String transferNo,
            Date transferDate,
            Long fromWarehouseId,
            Long toWarehouseId,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        WarehouseTransfer params = WarehouseTransfer.builder()
                .transferNo(transferNo)
                .transferDate(transferDate)
                .fromWarehouseId(fromWarehouseId)
                .toWarehouseId(toWarehouseId)
                .totalQuantity(totalQuantity)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertTransferRow(params);
        return generatedId(params.getId());
    }

    int insertTransferRow(WarehouseTransfer params);

    int insertTransferItem(
            @Param("transferId") Long transferId,
            @Param("lineNo") int lineNo,
            @Param("materialId") Long materialId,
            @Param("fromLocationId") Long fromLocationId,
            @Param("toLocationId") Long toLocationId,
            @Param("batchNo") String batchNo,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    int postTransfer(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int reverseTransfer(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("reason") String reason);

    long countChecks(@Param("keyword") String keyword);

    List<WarehouseCheck> checks(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    WarehouseCheckDetail checkById(@Param("id") Long id);

    List<WarehouseCheckUnitTotal> checkTotalsByCheckIds(
            @Param("checkIds") List<Long> checkIds);

    List<WarehouseCheckItem> checkItems(@Param("checkId") Long checkId);

    List<WarehouseCheckStock> checkStocks(
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId);

    default Long insertCheck(
            String checkNo,
            Date checkDate,
            Long warehouseId,
            Long locationId,
            String remark,
            Long userId) {
        WarehouseCheck params = WarehouseCheck.builder()
                .checkNo(checkNo)
                .checkDate(checkDate)
                .warehouseId(warehouseId)
                .locationId(locationId)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertCheckRow(params);
        return generatedId(params.getId());
    }

    int insertCheckRow(WarehouseCheck params);

    int insertCheckItem(
            @Param("checkId") Long checkId,
            @Param("stockId") Long stockId,
            @Param("lineNo") int lineNo,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("bookQuantity") BigDecimal bookQuantity);

    WarehouseCheckItem checkItemForUpdate(
            @Param("itemId") Long itemId,
            @Param("checkId") Long checkId);

    int updateCheckItem(
            @Param("itemId") Long itemId,
            @Param("actualQuantity") BigDecimal actualQuantity,
            @Param("differenceQuantity") BigDecimal differenceQuantity,
            @Param("resultType") String resultType,
            @Param("remark") String remark);

    BigDecimal checkActualTotal(@Param("checkId") Long checkId);

    BigDecimal checkDifferenceTotal(@Param("checkId") Long checkId);

    int countUnrecordedCheckItems(@Param("checkId") Long checkId);

    int updateCheckTotals(
            @Param("id") Long id,
            @Param("totalActual") BigDecimal totalActual,
            @Param("totalDifference") BigDecimal totalDifference,
            @Param("status") String status,
            @Param("submittedBy") Long submittedBy,
            @Param("submittedAt") Timestamp submittedAt);

    List<WarehouseCheckItem> postCheckItems(@Param("checkId") Long checkId);

    default Long insertAdjustmentFromCheck(
            String adjustNo,
            Long sourceCheckId,
            String remark,
            Long userId) {
        WarehouseAdjustment params = WarehouseAdjustment.builder()
                .adjustNo(adjustNo)
                .sourceCheckId(sourceCheckId)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertAdjustmentFromCheckRow(params);
        return generatedId(params.getId());
    }

    int insertAdjustmentFromCheckRow(WarehouseAdjustment params);

    int insertAdjustmentItem(
            @Param("adjustId") Long adjustId,
            @Param("lineNo") int lineNo,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    int postAdjustment(
            @Param("id") Long id,
            @Param("totalQuantity") BigDecimal totalQuantity,
            @Param("userId") Long userId);

    int postCheck(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelCheck(@Param("id") Long id);

    long countOtherIo(@Param("keyword") String keyword);

    List<WarehouseOtherIo> otherIo(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    WarehouseOtherIo otherIoById(@Param("id") Long id);

    default Long insertOtherIo(
            String ioNo,
            String ioType,
            Date businessDate,
            String sourceNo,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        WarehouseOtherIo params = WarehouseOtherIo.builder()
                .ioNo(ioNo)
                .ioType(ioType)
                .businessDate(businessDate)
                .sourceNo(sourceNo)
                .totalQuantity(totalQuantity)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertOtherIoRow(params);
        return generatedId(params.getId());
    }

    int insertOtherIoRow(WarehouseOtherIo params);

    int insertOtherIoItem(
            @Param("ioId") Long ioId,
            @Param("lineNo") int lineNo,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantity") BigDecimal quantity,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark);

    List<WarehouseOtherIoItem> otherIoItems(@Param("ioId") Long ioId);

    int postOtherIo(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelOtherIo(@Param("id") Long id);

    long countAdjustments(@Param("keyword") String keyword);

    List<WarehouseAdjustment> adjustments(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    WarehouseAdjustment adjustmentById(@Param("id") Long id);

    default Long insertAdjustment(
            String adjustNo,
            Date adjustDate,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        WarehouseAdjustment params = WarehouseAdjustment.builder()
                .adjustNo(adjustNo)
                .adjustDate(adjustDate)
                .totalQuantity(totalQuantity)
                .remark(remark)
                .createdBy(userId)
                .build();
        insertAdjustmentRow(params);
        return generatedId(params.getId());
    }

    int insertAdjustmentRow(WarehouseAdjustment params);

    List<WarehouseAdjustmentItem> adjustmentItems(@Param("adjustId") Long adjustId);

    int updateAdjustmentPosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelAdjustment(@Param("id") Long id);

    WarehouseStockRow lockedStock(@Param("id") Long id);

    WarehouseTransfer lockedTransfer(@Param("id") Long id);

    List<WarehouseTransferItem> transferItems(@Param("transferId") Long transferId);

    WarehouseCheck lockedCheck(@Param("id") Long id);

    WarehouseOtherIo lockedOtherIo(@Param("id") Long id);

    WarehouseAdjustment lockedAdjustment(@Param("id") Long id);

    BigDecimal stockAvailable(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo);

    BigDecimal currentUnitCost(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo);

    BigDecimal materialStandardCost(@Param("materialId") Long materialId);

    int insertStockLog(
            @Param("bizType") String bizType,
            @Param("bizNo") String bizNo,
            @Param("bizId") Long bizId,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("quantityChange") BigDecimal quantityChange,
            @Param("balanceAfter") BigDecimal balanceAfter,
            @Param("unitCost") BigDecimal unitCost,
            @Param("remark") String remark,
            @Param("userId") Long userId);

    int countMaterial(@Param("id") Long id);

    int countWarehouse(@Param("id") Long id);

    int countLocation(
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId);

    int countLocationById(@Param("id") Long id);

    static Long generatedId(Long id) {
        if (id != null) {
            return id;
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
    }
}
