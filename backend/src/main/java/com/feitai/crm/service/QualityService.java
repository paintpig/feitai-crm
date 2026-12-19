package com.feitai.crm.service;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.QualityDtos;
import com.feitai.crm.mapper.QualityMapper;
import com.feitai.crm.model.quality.DefectPareto;
import com.feitai.crm.model.quality.QualityDefectCode;
import com.feitai.crm.model.quality.QualityDefectInfo;
import com.feitai.crm.model.quality.QualityDefectRecord;
import com.feitai.crm.model.quality.QualityInspectionDetail;
import com.feitai.crm.model.quality.QualityInspectionItem;
import com.feitai.crm.model.quality.QualityInspectionLock;
import com.feitai.crm.model.quality.QualityInspectionView;
import com.feitai.crm.model.quality.QualityReferences;
import com.feitai.crm.model.quality.QualitySourceOption;
import com.feitai.crm.model.quality.QualityStandardItem;
import com.feitai.crm.model.quality.QualitySummary;
import com.feitai.crm.model.quality.StagePassRate;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class QualityService {

    private static final List<String> STAGES = Arrays.asList("IQC", "IPQC", "FQC", "OQC");
    private static final List<String> TERMINAL_STATUSES =
            Arrays.asList("已判定", "已审核", "已关闭");
    private static final List<String> JUDGE_LEVELS =
            Arrays.asList("关键项", "主要项", "一般项");

    private final QualityMapper qualityMapper;

    public QualityService(QualityMapper qualityMapper) {
        this.qualityMapper = qualityMapper;
    }

    @Transactional(readOnly = true)
    public QualitySummary summary() {
        return qualityMapper.summary();
    }

    @Transactional(readOnly = true)
    public List<StagePassRate> passRates() {
        return qualityMapper.passRates();
    }

    @Transactional(readOnly = true)
    public List<DefectPareto> pareto(Integer limit) {
        int safeLimit = limit == null || limit < 1 ? 20 : Math.min(limit, 100);
        return qualityMapper.defectPareto(safeLimit);
    }

    @Transactional(readOnly = true)
    public PageResult<QualityInspectionView> inspections(
            String stage, String keyword, Integer page, Integer pageSize) {
        String normalizedStage = normalizeOptionalStage(stage);
        int requestedPage = PageParams.page(page);
        int requestedPageSize = PageParams.pageSize(pageSize);
        int offset = PageParams.offset(requestedPage, requestedPageSize);
        String search = like(keyword);
        List<QualityInspectionView> items = qualityMapper.inspections(
                normalizedStage, search, offset, requestedPageSize);
        long total = qualityMapper.countInspections(normalizedStage, search);
        return new PageResult<>(items, total, requestedPage, requestedPageSize);
    }

    @Transactional(readOnly = true)
    public QualityInspectionDetail inspection(String stage, Long id) {
        return detail(normalizeStage(stage), id);
    }

    @Transactional(readOnly = true)
    public QualityReferences references(String stage, String keyword) {
        String normalizedStage = normalizeStage(stage);
        QualityReferences references = new QualityReferences();
        references.setStage(normalizedStage);
        references.setSources(
                qualityMapper.sourceOptions(normalizedStage, like(keyword)));
        return references;
    }

    @Transactional
    public QualityInspectionDetail create(
            String stage,
            QualityDtos.InspectionCreateRequest request,
            CurrentUser user) {
        String normalizedStage = normalizeStage(stage);
        QualitySourceOption source =
                qualityMapper.sourceOption(normalizedStage, request.sourceOptionId);
        if (source == null) {
            throw badRequest("来源单据不存在、未过账或不可用于当前检验环节");
        }
        validateSource(normalizedStage, source);
        if ("IPQC".equals(normalizedStage) && !StringUtils.hasText(request.process)) {
            throw badRequest("IPQC巡检必须选择工序");
        }

        QualityInspectionDetail inspection = new QualityInspectionDetail();
        inspection.setStage(normalizedStage);
        inspection.setInspectionNo(ErpSupport.documentNo(normalizedStage + "-"));
        inspection.setInspectionDate(ErpSupport.dateOrToday(request.inspectionDate));
        inspection.setSourceId(source.getSourceId());
        inspection.setSourceNo(source.getSourceNo());
        inspection.setSourceItemId("IQC".equals(normalizedStage)
                || "OQC".equals(normalizedStage) ? source.getId() : null);
        inspection.setBatchQty(request.batchQty == null
                ? ErpSupport.decimal(source.getQuantity()) : request.batchQty);
        inspection.setSampleQty(ErpSupport.decimal(request.sampleQty));
        inspection.setInspectorCode(trimToNull(request.inspectorCode));
        inspection.setReviewerCode(trimToNull(
                StringUtils.hasText(request.releaseCode)
                        ? request.releaseCode : request.reviewerCode));
        inspection.setProcess(trimToNull(request.process));
        inspection.setShift(trimToNull(request.shift));
        inspection.setMachineNo(trimToNull(request.machineNo));
        inspection.setBrand(trimToNull(request.brand));
        inspection.setCaseSpec(trimToNull(request.caseSpec));
        inspection.setRemark(trimToNull(request.remark));
        inspection.setProductModel(productModel(source));
        inspection.setMaterialCode(source.getItemCode());
        inspection.setMaterialName(source.getItemName());

        if ("IQC".equals(normalizedStage)) {
            inspection.setReceiptNo(source.getSourceNo());
            inspection.setPoNo(source.getParentNo());
            inspection.setSupplierCode(source.getPartnerCode());
            inspection.setSupplierName(source.getPartnerName());
            inspection.setBatchNo(source.getBatchNo());
            inspection.setProductModel(source.getItemName());
        } else if ("OQC".equals(normalizedStage)) {
            inspection.setDeliveryNo(source.getSourceNo());
            inspection.setSoNo(source.getParentNo());
            inspection.setCustomerCode(source.getPartnerCode());
            inspection.setCustomerName(source.getPartnerName());
        } else {
            inspection.setWorkOrderNo(source.getSourceNo());
        }

        qualityMapper.insertInspection(normalizedStage, inspection, actor(user));
        List<QualityStandardItem> standards = qualityMapper.standards(
                normalizedStage,
                "IPQC".equals(normalizedStage) ? inspection.getProcess() : null,
                true);
        if (standards.isEmpty()) {
            throw badRequest("当前检验环节没有启用中的检验标准，请先维护检验项目");
        }
        for (QualityStandardItem standard : standards) {
            qualityMapper.insertInspectionItem(
                    normalizedStage, inspection.getId(), standard, actor(user));
        }
        return detail(normalizedStage, inspection.getId());
    }

    @Transactional
    public QualityInspectionDetail judge(
            String stage,
            Long inspectionId,
            Long itemId,
            QualityDtos.JudgeRequest request,
            CurrentUser user) {
        String normalizedStage = normalizeStage(stage);
        QualityInspectionLock inspection = requiredLock(normalizedStage, inspectionId);
        if (TERMINAL_STATUSES.contains(inspection.getStatus())) {
            throw conflict("当前单据已完成判定，不能继续修改检验结果");
        }
        QualityInspectionItem item = qualityMapper
                .inspectionItems(normalizedStage, inspectionId)
                .stream()
                .filter(candidate -> itemId.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "检验项目不存在"));

        String defectCode = trimToNull(request.defectCode);
        BigDecimal defectQty = ErpSupport.decimal(request.defectQty);
        if (defectQty.signum() < 0) {
            throw badRequest("不良数量不能小于 0");
        }
        if (request.dutyType != null && (request.dutyType < 1 || request.dutyType > 6)) {
            throw badRequest("责任归属类型不正确");
        }
        if ((defectCode == null) != (defectQty.signum() == 0)) {
            throw badRequest("判定 NG 时必须同时填写缺陷代码和不良数量");
        }

        QualityDefectInfo defect = null;
        if (defectCode != null) {
            defect = qualityMapper.defectInfo(defectCode);
            if (defect == null) {
                throw badRequest("缺陷代码不存在或已停用");
            }
            if (StringUtils.hasText(defect.getApplyStage())
                    && !Arrays.asList(defect.getApplyStage().replace(" ", "").split(","))
                            .contains(normalizedStage)) {
                throw badRequest("缺陷代码不适用于当前检验环节");
            }
            item.setJudgeResult("NG");
        } else {
            item.setJudgeResult("OK");
        }
        item.setMeasuredValue(trimToNull(request.measuredValue));
        item.setDefectCode(defectCode);
        item.setDefectQty(defectQty);
        item.setDisposal(trimToNull(request.disposal));
        item.setRemark(trimToNull(request.remark));
        qualityMapper.judgeItem(normalizedStage, item, actor(user));
        qualityMapper.updateInspectionStatus(
                normalizedStage, inspectionId, "检验中", actor(user));
        qualityMapper.deleteDefectRecordForItem(
                normalizedStage, sourceTable(normalizedStage), item.getId());

        if ("NG".equals(item.getJudgeResult())) {
            qualityMapper.upsertDefectRecord(
                    normalizedStage,
                    sourceTable(normalizedStage),
                    inspection,
                    item,
                    defect,
                    request.dutyType,
                    trimToNull(request.dutyName),
                    actor(user));
        }
        return detail(normalizedStage, inspectionId);
    }

    @Transactional
    public QualityInspectionDetail conclude(
            String stage, Long inspectionId, CurrentUser user) {
        String normalizedStage = normalizeStage(stage);
        QualityInspectionLock inspection = requiredLock(normalizedStage, inspectionId);
        if (TERMINAL_STATUSES.contains(inspection.getStatus())) {
            throw conflict("单据已经判定，不能重复汇总");
        }
        List<QualityInspectionItem> items =
                qualityMapper.inspectionItems(normalizedStage, inspectionId);
        if (items.isEmpty()) {
            throw badRequest("尚无检验明细，不能生成批次结论");
        }
        boolean unfinished = items.stream()
                .anyMatch(item -> !StringUtils.hasText(item.getJudgeResult()));
        if (unfinished) {
            throw badRequest("仍有检验项目未判定，不能生成批次结论");
        }

        long criticalNg = countNg(items, "关键项");
        long majorNg = countNg(items, "主要项");
        String conclusion;
        if (criticalNg > 0) {
            conclusion = "OQC".equals(normalizedStage) ? "拒放出货" : "不合格";
        } else if (majorNg > 0) {
            conclusion = majorNgConclusion(normalizedStage);
        } else {
            conclusion = "OQC".equals(normalizedStage) ? "放行" : "合格";
        }
        qualityMapper.conclude(
                normalizedStage, inspectionId, conclusion, actor(user));
        return detail(normalizedStage, inspectionId);
    }

    @Transactional
    public QualityInspectionDetail review(
            String stage,
            Long inspectionId,
            QualityDtos.DecisionRequest request,
            CurrentUser user) {
        String normalizedStage = normalizeStage(stage);
        if (!"IQC".equals(normalizedStage) && !"OQC".equals(normalizedStage)) {
            throw badRequest("只有 IQC 和 OQC 单据需要执行审核放行");
        }
        QualityInspectionLock inspection = requiredLock(normalizedStage, inspectionId);
        if (!"已判定".equals(inspection.getStatus())) {
            throw conflict("单据尚未完成批次判定，不能执行审核或放行");
        }
        String action = request.action == null ? "" : request.action.trim();
        String status;
        String conclusion = inspection.getConclusion();
        int releaseFlag = 0;

        if ("IQC".equals(normalizedStage)) {
            if ("隔离".equals(action)) {
                if (!"不合格".equals(inspection.getConclusion())) {
                    throw badRequest("只有不合格批次可以执行隔离");
                }
                status = "已关闭";
            } else if ("特采接收".equals(action)) {
                if (!"不合格".equals(inspection.getConclusion())
                        && !"让步接收".equals(inspection.getConclusion())) {
                    throw badRequest("当前结论不适用特采接收");
                }
                status = "已审核";
                releaseFlag = 1;
            } else if ("入库放行".equals(action)) {
                if ("不合格".equals(inspection.getConclusion())) {
                    throw badRequest("不合格批次不能直接入库放行，请选择特采接收或隔离");
                }
                status = "已审核";
                releaseFlag = 1;
            } else {
                throw badRequest("IQC 审核动作仅支持：入库放行、特采接收、隔离");
            }
        } else if (Arrays.asList("放行", "暂缓放行", "拒放出货").contains(action)) {
            conclusion = action;
            if ("放行".equals(action)) {
                status = "已审核";
            } else if ("拒放出货".equals(action)) {
                status = "已关闭";
            } else {
                status = "已判定";
            }
        } else {
            throw badRequest("OQC 放行动作仅支持：放行、暂缓放行、拒放出货");
        }

        String suffix = "；" + action;
        if (StringUtils.hasText(request.remark)) {
            suffix += "：" + request.remark.trim();
        }
        qualityMapper.review(
                normalizedStage,
                inspectionId,
                status,
                conclusion,
                actor(user),
                releaseFlag,
                suffix,
                actor(user));
        return detail(normalizedStage, inspectionId);
    }

    @Transactional(readOnly = true)
    public List<QualityStandardItem> standards(
            String stage, String process, Boolean activeOnly) {
        return qualityMapper.standards(
                normalizeOptionalStage(stage),
                trimToNull(process),
                activeOnly == null || activeOnly);
    }

    @Transactional
    public QualityStandardItem createStandard(
            QualityDtos.StandardItemRequest request, CurrentUser user) {
        QualityStandardItem item = standardFrom(request);
        validateStandard(item, null);
        qualityMapper.insertStandard(item, actor(user));
        return qualityMapper.standardById(item.getId());
    }

    @Transactional
    public QualityStandardItem updateStandard(
            Long id, QualityDtos.StandardItemRequest request, CurrentUser user) {
        if (qualityMapper.standardById(id) == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "检验标准不存在");
        }
        QualityStandardItem item = standardFrom(request);
        item.setId(id);
        validateStandard(item, id);
        qualityMapper.updateStandard(item, actor(user));
        return qualityMapper.standardById(id);
    }

    @Transactional(readOnly = true)
    public List<QualityDefectCode> defects(String stage, Boolean activeOnly) {
        return qualityMapper.defects(
                normalizeOptionalStage(stage), activeOnly == null || activeOnly);
    }

    @Transactional
    public QualityDefectCode createDefect(
            QualityDtos.DefectCodeRequest request, CurrentUser user) {
        QualityDefectCode item = defectFrom(request);
        validateDefect(item, null);
        qualityMapper.insertDefectCode(item, actor(user));
        return qualityMapper.defectCodeById(item.getId());
    }

    @Transactional
    public QualityDefectCode updateDefect(
            Long id, QualityDtos.DefectCodeRequest request, CurrentUser user) {
        if (qualityMapper.defectCodeById(id) == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "缺陷代码不存在");
        }
        QualityDefectCode item = defectFrom(request);
        item.setId(id);
        validateDefect(item, id);
        qualityMapper.updateDefectCode(item, actor(user));
        return qualityMapper.defectCodeById(id);
    }

    @Transactional(readOnly = true)
    public PageResult<QualityDefectRecord> defectRecords(
            String stage,
            String status,
            String keyword,
            Integer page,
            Integer pageSize) {
        int requestedPage = PageParams.page(page);
        int requestedPageSize = PageParams.pageSize(pageSize);
        String normalizedStage = normalizeOptionalStage(stage);
        String normalizedStatus = trimToNull(status);
        String search = like(keyword);
        List<QualityDefectRecord> items = qualityMapper.defectRecords(
                normalizedStage,
                normalizedStatus,
                search,
                PageParams.offset(requestedPage, requestedPageSize),
                requestedPageSize);
        long total = qualityMapper.countDefectRecords(
                normalizedStage, normalizedStatus, search);
        return new PageResult<>(items, total, requestedPage, requestedPageSize);
    }

    @Transactional
    public QualityDefectRecord updateDefectRecord(
            Long id,
            QualityDtos.DefectDispositionRequest request,
            CurrentUser user) {
        QualityDefectRecord record = qualityMapper.defectRecordById(id);
        if (record == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "不良台账记录不存在");
        }
        if (!Arrays.asList("开放", "已处理", "已关闭").contains(request.recordStatus)) {
            throw badRequest("不良台账状态仅支持：开放、已处理、已关闭");
        }
        if (request.dutyType != null && (request.dutyType < 1 || request.dutyType > 6)) {
            throw badRequest("责任归属类型不正确");
        }
        record.setRecordStatus(request.recordStatus);
        record.setDutyType(request.dutyType);
        record.setDutyName(valueOrExisting(request.dutyName, record.getDutyName()));
        record.setHandlerCode(valueOrExisting(request.handlerCode, record.getHandlerCode()));
        record.setDisposalCode(valueOrExisting(request.disposalCode, record.getDisposalCode()));
        record.setRemark(valueOrExisting(request.remark, record.getRemark()));
        qualityMapper.updateDefectRecord(id, record, actor(user));
        return qualityMapper.defectRecordById(id);
    }

    private QualityInspectionDetail detail(String stage, Long id) {
        QualityInspectionDetail detail;
        if ("IQC".equals(stage)) {
            detail = qualityMapper.iqcDetail(id);
        } else if ("IPQC".equals(stage)) {
            detail = qualityMapper.ipqcDetail(id);
        } else if ("FQC".equals(stage)) {
            detail = qualityMapper.fqcDetail(id);
        } else {
            detail = qualityMapper.oqcDetail(id);
        }
        if (detail == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "质检单据不存在");
        }
        detail.setItems(qualityMapper.inspectionItems(stage, id));
        return detail;
    }

    private QualityInspectionLock requiredLock(String stage, Long id) {
        QualityInspectionLock inspection = qualityMapper.lockedInspection(stage, id);
        if (inspection == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "质检单据不存在");
        }
        return inspection;
    }

    private void validateSource(String stage, QualitySourceOption source) {
        if (("IQC".equals(stage) || "OQC".equals(stage))
                && !Arrays.asList("DRAFT", "POSTED").contains(source.getSourceStatus())) {
            throw badRequest("来源单据状态不可用于当前检验环节");
        }
        if ("FQC".equals(stage) && !"COMPLETED".equals(source.getSourceStatus())) {
            throw badRequest("FQC只允许关联已完工的生产工单");
        }
        if ("IPQC".equals(stage)
                && !Arrays.asList("RELEASED", "IN_PROGRESS", "COMPLETED")
                        .contains(source.getSourceStatus())) {
            throw badRequest("IPQC来源工单尚未下达");
        }
    }

    private QualityStandardItem standardFrom(QualityDtos.StandardItemRequest request) {
        QualityStandardItem item = new QualityStandardItem();
        item.setItemCode(request.itemCode.trim());
        item.setStage(normalizeStage(request.stage));
        item.setProcess(request.process.trim());
        item.setItemName(request.itemName.trim());
        item.setMethodTool(trimToNull(request.methodTool));
        item.setStandardReq(trimToNull(request.standardReq));
        item.setAqlPlan(trimToNull(request.aqlPlan));
        item.setFrequency(trimToNull(request.frequency));
        item.setJudgeLevel(trimToNull(request.judgeLevel));
        item.setSortNo(request.sortNo == null ? 0 : request.sortNo);
        item.setStatus(request.status == null ? 1 : request.status);
        item.setRemark(trimToNull(request.remark));
        return item;
    }

    private QualityDefectCode defectFrom(QualityDtos.DefectCodeRequest request) {
        QualityDefectCode item = new QualityDefectCode();
        item.setDefectCode(request.defectCode.trim().toUpperCase(Locale.ROOT));
        item.setDefectCategory(request.defectCategory.trim());
        item.setDefectDesc(request.defectDesc.trim());
        item.setApplyStage(normalizeApplyStages(request.applyStage));
        item.setJudgeLevel(trimToNull(request.judgeLevel));
        item.setStatus(request.status == null ? 1 : request.status);
        item.setRemark(trimToNull(request.remark));
        return item;
    }

    private void validateStandard(QualityStandardItem item, Long excludedId) {
        if (!JUDGE_LEVELS.contains(item.getJudgeLevel())) {
            throw badRequest("判定级别仅支持：关键项、主要项、一般项");
        }
        if (item.getStatus() == null || (item.getStatus() != 0 && item.getStatus() != 1)) {
            throw badRequest("启用状态不正确");
        }
        if (qualityMapper.countStandardCode(item.getItemCode(), excludedId) > 0) {
            throw conflict("检验项目编码已存在");
        }
    }

    private void validateDefect(QualityDefectCode item, Long excludedId) {
        if (!JUDGE_LEVELS.contains(item.getJudgeLevel())) {
            throw badRequest("判定级别仅支持：关键项、主要项、一般项");
        }
        if (item.getStatus() == null || (item.getStatus() != 0 && item.getStatus() != 1)) {
            throw badRequest("启用状态不正确");
        }
        if (qualityMapper.countDefectCode(item.getDefectCode(), excludedId) > 0) {
            throw conflict("缺陷代码已存在");
        }
    }

    private String normalizeApplyStages(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String[] values = value.toUpperCase(Locale.ROOT).split(",");
        StringBuilder result = new StringBuilder();
        for (String stage : values) {
            String normalized = stage.trim();
            if (!STAGES.contains(normalized)) {
                throw badRequest("缺陷适用环节不正确");
            }
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(normalized);
        }
        return result.toString();
    }

    private String normalizeStage(String value) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!STAGES.contains(normalized)) {
            throw badRequest("检验环节仅支持 IQC、IPQC、FQC、OQC");
        }
        return normalized;
    }

    private String normalizeOptionalStage(String value) {
        return StringUtils.hasText(value) ? normalizeStage(value) : null;
    }

    private long countNg(List<QualityInspectionItem> items, String judgeLevel) {
        return items.stream()
                .filter(item -> judgeLevel.equals(item.getJudgeLevel()))
                .filter(item -> "NG".equals(item.getJudgeResult()))
                .count();
    }

    private String majorNgConclusion(String stage) {
        if ("IQC".equals(stage)) {
            return "让步接收";
        }
        if ("IPQC".equals(stage)) {
            return "合格(返工)";
        }
        if ("FQC".equals(stage)) {
            return "合格(让步待定)";
        }
        return "暂缓放行";
    }

    private String productModel(QualitySourceOption source) {
        if (!StringUtils.hasText(source.getSpecification())) {
            return source.getItemName();
        }
        return source.getItemName() + " / " + source.getSpecification();
    }

    private String sourceTable(String stage) {
        return "qc_" + stage.toLowerCase(Locale.ROOT) + "_item";
    }

    private String actor(CurrentUser user) {
        if (user == null || !StringUtils.hasText(user.username)) {
            return "SYSTEM";
        }
        return user.username;
    }

    private String like(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String valueOrExisting(String value, String existing) {
        return StringUtils.hasText(value) ? value.trim() : existing;
    }

    private ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
