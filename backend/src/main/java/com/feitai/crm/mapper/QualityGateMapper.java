package com.feitai.crm.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface QualityGateMapper {

    int releaseIqcStock(
            @Param("inspectionId") Long inspectionId,
            @Param("qualityStatus") String qualityStatus,
            @Param("operator") String operator);

    int releaseFqcStock(
            @Param("workOrderId") Long workOrderId,
            @Param("qualityStatus") String qualityStatus,
            @Param("operator") String operator);

    int releasedOqcCount(
            @Param("deliveryId") Long deliveryId,
            @Param("deliveryItemId") Long deliveryItemId);

    int insertReleaseEvent(
            @Param("stage") String stage,
            @Param("inspectionId") Long inspectionId,
            @Param("action") String action,
            @Param("previousStatus") String previousStatus,
            @Param("releasedStatus") String releasedStatus,
            @Param("affectedStockCount") int affectedStockCount,
            @Param("operator") String operator,
            @Param("remark") String remark);
}
