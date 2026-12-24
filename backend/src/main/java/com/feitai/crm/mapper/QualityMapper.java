package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.quality.DefectPareto;
import com.feitai.crm.model.quality.QualityDefectCode;
import com.feitai.crm.model.quality.QualityDefectInfo;
import com.feitai.crm.model.quality.QualityDefectRecord;
import com.feitai.crm.model.quality.QualityInspectionDetail;
import com.feitai.crm.model.quality.QualityInspectionItem;
import com.feitai.crm.model.quality.QualityInspectionLock;
import com.feitai.crm.model.quality.QualityInspectionView;
import com.feitai.crm.model.quality.QualityPlan;
import com.feitai.crm.model.quality.QualityPlanItem;
import com.feitai.crm.model.quality.QualitySample;
import com.feitai.crm.model.quality.QualitySourceOption;
import com.feitai.crm.model.quality.QualityStandardItem;
import com.feitai.crm.model.quality.QualitySummary;
import com.feitai.crm.model.quality.StagePassRate;
import org.apache.ibatis.annotations.Param;

public interface QualityMapper {

    QualitySummary summary();

    List<StagePassRate> passRates();

    List<DefectPareto> defectPareto(@Param("limit") int limit);

    List<QualityInspectionView> inspections(
            @Param("stage") String stage,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    Long countInspections(
            @Param("stage") String stage,
            @Param("keyword") String keyword);

    QualityInspectionDetail iqcDetail(@Param("id") Long id);

    QualityInspectionDetail ipqcDetail(@Param("id") Long id);

    QualityInspectionDetail fqcDetail(@Param("id") Long id);

    QualityInspectionDetail oqcDetail(@Param("id") Long id);

    List<QualityInspectionItem> inspectionItems(
            @Param("stage") String stage,
            @Param("mainId") Long mainId);

    QualityInspectionLock lockedInspection(
            @Param("stage") String stage,
            @Param("id") Long id);

    int unreleasedOqcDeliveryItemCount(@Param("deliveryId") Long deliveryId);

    List<QualityStandardItem> standards(
            @Param("stage") String stage,
            @Param("process") String process,
            @Param("activeOnly") boolean activeOnly);

    List<QualityPlan> plans(
            @Param("stage") String stage,
            @Param("status") String status);

    QualityPlan planById(@Param("id") Long id);

    QualityPlan matchedPlan(
            @Param("stage") String stage,
            @Param("materialCode") String materialCode,
            @Param("productModel") String productModel,
            @Param("customerCode") String customerCode,
            @Param("supplierCode") String supplierCode,
            @Param("process") String process);

    List<QualityPlanItem> planItems(@Param("planId") Long planId);

    Integer nextPlanVersion(@Param("planCode") String planCode);

    int countPlanCodeVersion(
            @Param("planCode") String planCode,
            @Param("excludedId") Long excludedId);

    void insertPlan(
            @Param("plan") QualityPlan plan,
            @Param("actor") String actor);

    void updatePlan(
            @Param("plan") QualityPlan plan,
            @Param("actor") String actor);

    void deletePlanItems(@Param("planId") Long planId);

    void insertPlanItem(
            @Param("planId") Long planId,
            @Param("item") QualityPlanItem item,
            @Param("actor") String actor);

    void activatePlan(
            @Param("id") Long id,
            @Param("planCode") String planCode,
            @Param("actor") String actor);

    void retirePlan(
            @Param("id") Long id,
            @Param("actor") String actor);

    QualityStandardItem standardById(@Param("id") Long id);

    int countStandardCode(
            @Param("itemCode") String itemCode,
            @Param("excludedId") Long excludedId);

    void insertStandard(
            @Param("item") QualityStandardItem item,
            @Param("actor") String actor);

    void updateStandard(
            @Param("item") QualityStandardItem item,
            @Param("actor") String actor);

    List<QualityDefectCode> defects(
            @Param("stage") String stage,
            @Param("activeOnly") boolean activeOnly);

    QualityDefectCode defectCodeById(@Param("id") Long id);

    int countDefectCode(
            @Param("defectCode") String defectCode,
            @Param("excludedId") Long excludedId);

    void insertDefectCode(
            @Param("item") QualityDefectCode item,
            @Param("actor") String actor);

    void updateDefectCode(
            @Param("item") QualityDefectCode item,
            @Param("actor") String actor);

    List<QualitySourceOption> sourceOptions(
            @Param("stage") String stage,
            @Param("keyword") String keyword);

    QualitySourceOption sourceOption(
            @Param("stage") String stage,
            @Param("id") Long id);

    void insertInspection(
            @Param("stage") String stage,
            @Param("inspection") QualityInspectionDetail inspection,
            @Param("actor") String actor);

    void insertInspectionItem(
            @Param("stage") String stage,
            @Param("mainId") Long mainId,
            @Param("standard") QualityStandardItem standard,
            @Param("actor") String actor);

    void insertPlanInspectionItem(
            @Param("stage") String stage,
            @Param("mainId") Long mainId,
            @Param("item") QualityPlanItem item,
            @Param("actor") String actor);

    void updateInspectionStatus(
            @Param("stage") String stage,
            @Param("id") Long id,
            @Param("status") String status,
            @Param("actor") String actor);

    void judgeItem(
            @Param("stage") String stage,
            @Param("item") QualityInspectionItem item,
            @Param("actor") String actor);

    List<QualitySample> samples(
            @Param("stage") String stage,
            @Param("mainId") Long mainId);

    List<QualitySample> itemSamples(
            @Param("stage") String stage,
            @Param("inspectionItemId") Long inspectionItemId);

    void upsertSample(
            @Param("stage") String stage,
            @Param("mainId") Long mainId,
            @Param("inspectionItemId") Long inspectionItemId,
            @Param("sample") QualitySample sample,
            @Param("actor") String actor);

    void updateItemFromSamples(
            @Param("stage") String stage,
            @Param("itemId") Long itemId,
            @Param("judgeResult") String judgeResult,
            @Param("measuredValue") String measuredValue,
            @Param("defectCode") String defectCode,
            @Param("defectQty") java.math.BigDecimal defectQty,
            @Param("actor") String actor);

    QualityDefectInfo defectInfo(@Param("defectCode") String defectCode);

    void deleteDefectRecordForItem(
            @Param("stage") String stage,
            @Param("sourceTable") String sourceTable,
            @Param("orderItemId") Long orderItemId);

    void upsertDefectRecord(
            @Param("stage") String stage,
            @Param("sourceTable") String sourceTable,
            @Param("inspection") QualityInspectionLock inspection,
            @Param("item") QualityInspectionItem item,
            @Param("defect") QualityDefectInfo defect,
            @Param("dutyType") Integer dutyType,
            @Param("dutyName") String dutyName,
            @Param("actor") String actor);

    void conclude(
            @Param("stage") String stage,
            @Param("id") Long id,
            @Param("conclusion") String conclusion,
            @Param("actor") String actor);

    void review(
            @Param("stage") String stage,
            @Param("id") Long id,
            @Param("status") String status,
            @Param("conclusion") String conclusion,
            @Param("reviewer") String reviewer,
            @Param("releaseFlag") int releaseFlag,
            @Param("remarkSuffix") String remarkSuffix,
            @Param("actor") String actor);

    List<QualityDefectRecord> defectRecords(
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    Long countDefectRecords(
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("keyword") String keyword);

    QualityDefectRecord defectRecordById(@Param("id") Long id);

    void updateDefectRecord(
            @Param("id") Long id,
            @Param("record") QualityDefectRecord record,
            @Param("actor") String actor);
}
