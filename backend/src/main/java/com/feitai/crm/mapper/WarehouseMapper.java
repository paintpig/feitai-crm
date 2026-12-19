package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.http.HttpStatus;

@Mapper
public interface WarehouseMapper {

    long countActiveFreezes();

    long countDraftTransfers();

    long countPendingChecks();

    long countDraftOtherIo();

    long countDraftAdjustments();

    List<Map<String, Object>> locations();

    int locationCodeCount(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode);

    default Long insertLocation(
            Long warehouseId,
            String locationCode,
            String locationName,
            int status) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("warehouseId", warehouseId);
        params.put("locationCode", locationCode);
        params.put("locationName", locationName);
        params.put("status", status);
        insertLocationRow(params);
        return generatedId(params);
    }

    int insertLocationRow(Map<String, Object> params);

    Long locationWarehouseId(@Param("id") Long id);

    int locationStockCount(@Param("id") Long id);

    int locationCodeCountExcluding(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode,
            @Param("id") Long id);

    int updateLocation(
            @Param("id") Long id,
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode,
            @Param("locationName") String locationName,
            @Param("status") int status);

    List<Map<String, Object>> freezes();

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
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("freezeNo", freezeNo);
        params.put("stockId", stockId);
        params.put("materialId", materialId);
        params.put("warehouseId", warehouseId);
        params.put("locationId", locationId);
        params.put("batchNo", batchNo);
        params.put("freezeType", freezeType);
        params.put("quantity", quantity);
        params.put("sourceNo", sourceNo);
        params.put("remark", remark);
        params.put("userId", userId);
        insertFreezeRow(params);
        return generatedId(params);
    }

    int insertFreezeRow(Map<String, Object> params);

    Map<String, Object> lockedFreeze(@Param("id") Long id);

    int decreaseLockedQuantity(
            @Param("stockId") Long stockId,
            @Param("quantity") BigDecimal quantity);

    int updateFreeze(
            @Param("id") Long id,
            @Param("remainingQuantity") BigDecimal remainingQuantity,
            @Param("status") String status,
            @Param("releasedAt") Timestamp releasedAt,
            @Param("releasedBy") Long releasedBy);

    List<Map<String, Object>> transfers();

    default Long insertTransfer(
            String transferNo,
            Date transferDate,
            Long fromWarehouseId,
            Long toWarehouseId,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("transferNo", transferNo);
        params.put("transferDate", transferDate);
        params.put("fromWarehouseId", fromWarehouseId);
        params.put("toWarehouseId", toWarehouseId);
        params.put("totalQuantity", totalQuantity);
        params.put("remark", remark);
        params.put("userId", userId);
        insertTransferRow(params);
        return generatedId(params);
    }

    int insertTransferRow(Map<String, Object> params);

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

    List<Map<String, Object>> checks();

    List<Map<String, Object>> checkItems(@Param("checkId") Long checkId);

    List<Map<String, Object>> checkStocks(
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId);

    default Long insertCheck(
            String checkNo,
            Date checkDate,
            Long warehouseId,
            Long locationId,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("checkNo", checkNo);
        params.put("checkDate", checkDate);
        params.put("warehouseId", warehouseId);
        params.put("locationId", locationId);
        params.put("remark", remark);
        params.put("userId", userId);
        insertCheckRow(params);
        return generatedId(params);
    }

    int insertCheckRow(Map<String, Object> params);

    int insertCheckItem(
            @Param("checkId") Long checkId,
            @Param("stockId") Long stockId,
            @Param("lineNo") int lineNo,
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("batchNo") String batchNo,
            @Param("bookQuantity") BigDecimal bookQuantity);

    List<Map<String, Object>> checkItemForUpdate(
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

    List<Map<String, Object>> postCheckItems(@Param("checkId") Long checkId);

    default Long insertAdjustmentFromCheck(
            String adjustNo,
            Long sourceCheckId,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("adjustNo", adjustNo);
        params.put("sourceCheckId", sourceCheckId);
        params.put("remark", remark);
        params.put("userId", userId);
        insertAdjustmentFromCheckRow(params);
        return generatedId(params);
    }

    int insertAdjustmentFromCheckRow(Map<String, Object> params);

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

    List<Map<String, Object>> otherIo();

    default Long insertOtherIo(
            String ioNo,
            String ioType,
            Date businessDate,
            String sourceNo,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("ioNo", ioNo);
        params.put("ioType", ioType);
        params.put("businessDate", businessDate);
        params.put("sourceNo", sourceNo);
        params.put("totalQuantity", totalQuantity);
        params.put("remark", remark);
        params.put("userId", userId);
        insertOtherIoRow(params);
        return generatedId(params);
    }

    int insertOtherIoRow(Map<String, Object> params);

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

    List<Map<String, Object>> otherIoItems(@Param("ioId") Long ioId);

    int postOtherIo(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelOtherIo(@Param("id") Long id);

    List<Map<String, Object>> adjustments();

    default Long insertAdjustment(
            String adjustNo,
            Date adjustDate,
            BigDecimal totalQuantity,
            String remark,
            Long userId) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("adjustNo", adjustNo);
        params.put("adjustDate", adjustDate);
        params.put("totalQuantity", totalQuantity);
        params.put("remark", remark);
        params.put("userId", userId);
        insertAdjustmentRow(params);
        return generatedId(params);
    }

    int insertAdjustmentRow(Map<String, Object> params);

    List<Map<String, Object>> adjustmentItems(@Param("adjustId") Long adjustId);

    int updateAdjustmentPosted(
            @Param("id") Long id,
            @Param("userId") Long userId);

    int cancelAdjustment(@Param("id") Long id);

    Map<String, Object> lockedStock(@Param("id") Long id);

    Map<String, Object> lockedTransfer(@Param("id") Long id);

    List<Map<String, Object>> transferItems(@Param("transferId") Long transferId);

    Map<String, Object> lockedCheck(@Param("id") Long id);

    Map<String, Object> lockedOtherIo(@Param("id") Long id);

    Map<String, Object> lockedAdjustment(@Param("id") Long id);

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

    static Long generatedId(Map<String, Object> params) {
        Object value = params.get("id");
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
    }
}
