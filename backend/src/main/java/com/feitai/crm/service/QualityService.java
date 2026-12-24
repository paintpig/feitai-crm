package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
import com.feitai.crm.model.quality.QualityPlan;
import com.feitai.crm.model.quality.QualityPlanItem;
import com.feitai.crm.model.quality.QualityReferences;
import com.feitai.crm.model.quality.QualitySample;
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
    private final WarehouseService warehouseService;

    public QualityService(
            QualityMapper qualityMapper,
            WarehouseService warehouseService) {
        this.qualityMapper = qualityMapper;
        this.warehouseService = warehouseService;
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
    public void requireDeliveryReleased(Long deliveryId) {
        int unreleased = qualityMapper.unreleasedOqcDeliveryItemCount(deliveryId);
        if (unreleased > 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "销售出库前必须完成 OQC 审核放行，当前仍有 " + unreleased + " 条出库明细未放行");
        }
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
        inspection.setSourceItemId(Arrays.asList("IQC", "FQC", "OQC")
                .contains(normalizedStage) ? source.getId() : null);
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
        } else if ("FQC".equals(normalizedStage)) {
            inspection.setWorkOrderNo(source.getParentNo());
            inspection.setBatchNo(source.getBatchNo());
        } else {
            inspection.setWorkOrderNo(source.getSourceNo());
        }

        QualityPlan selectedPlan = null;
        if (request.planId != null) {
            selectedPlan = qualityMapper.planById(request.planId);
            if (selectedPlan == null || !normalizedStage.equals(selectedPlan.getStage())) {
                throw badRequest("检验方案不存在或与当前检验环节不匹配");
            }
            if (!"ACTIVE".equals(selectedPlan.getStatus())) {
                throw badRequest("只有已生效的检验方案可以用于发起检验");
            }
            inspection.setPlanId(selectedPlan.getId());
            inspection.setPlanCode(selectedPlan.getPlanCode());
            inspection.setPlanName(selectedPlan.getPlanName());
            inspection.setPlanVersion(selectedPlan.getVersionNo());
        }

        qualityMapper.insertInspection(normalizedStage, inspection, actor(user));
        if (selectedPlan != null) {
            List<QualityPlanItem> planItems = qualityMapper.planItems(selectedPlan.getId());
            if (planItems.isEmpty()) {
                throw badRequest("所选检验方案没有启用的检验项目");
            }
            for (QualityPlanItem planItem : planItems) {
                if (Integer.valueOf(1).equals(planItem.getStatus())) {
                    qualityMapper.insertPlanInspectionItem(
                            normalizedStage, inspection.getId(), planItem, actor(user));
                }
            }
        } else {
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
        if ("NUMERIC".equals(item.getValueType())) {
            List<QualitySample> samples =
                    qualityMapper.itemSamples(normalizedStage, itemId);
            String automaticResult = validateNumericSampleResult(item, samples);
            item.setJudgeResult(automaticResult);
            if ("NG".equals(automaticResult)) {
                defectCode = null;
                defectQty = BigDecimal.ZERO;
                for (QualitySample sample : samples) {
                    if ("NG".equals(effectiveSampleResult(sample))) {
                        defectCode = trimToNull(sample.getDefectCode());
                        defectQty = defectQty.add(ErpSupport.decimal(sample.getDefectQty()));
                    }
                }
                if (!StringUtils.hasText(defectCode) || defectQty.signum() <= 0) {
                    throw badRequest("数值型项目自动判定 NG 时必须登记缺陷代码和不良数量");
                }
            } else {
                defectCode = null;
                defectQty = BigDecimal.ZERO;
            }
        } else {
            if ((defectCode == null) != (defectQty.signum() == 0)) {
                throw badRequest("判定 NG 时必须同时填写缺陷代码和不良数量");
            }
            item.setJudgeResult(defectCode == null ? "OK" : "NG");
            item.setMeasuredValue(trimToNull(request.measuredValue));
        }
        item.setDefectCode(defectCode);
        item.setDefectQty(defectQty);
        item.setDisposal(trimToNull(request.disposal));
        item.setRemark(trimToNull(request.remark));

        QualityDefectInfo defect = null;
        if ("NG".equals(item.getJudgeResult())) {
            defect = qualityMapper.defectInfo(defectCode);
            if (defect == null) {
                throw badRequest("缺陷代码不存在或已停用");
            }
            if (StringUtils.hasText(defect.getApplyStage())
                    && !Arrays.asList(defect.getApplyStage().replace(" ", "").split(","))
                            .contains(normalizedStage)) {
                throw badRequest("缺陷代码不适用于当前检验环节");
            }
        }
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
        if (!Arrays.asList("IQC", "FQC", "OQC").contains(normalizedStage)) {
            throw badRequest("只有 IQC、FQC 和 OQC 单据需要执行审核放行");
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
                boolean criticalNg = qualityMapper
                        .inspectionItems(normalizedStage, inspectionId)
                        .stream()
                        .anyMatch(item -> "关键项".equals(item.getJudgeLevel())
                                && "NG".equals(item.getJudgeResult()));
                if (criticalNg) {
                    throw badRequest("关键项 NG 不得普通特采接收，请完成根因分析和技术评审");
                }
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
        } else if ("FQC".equals(normalizedStage)) {
            if ("放行".equals(action)) {
                if (!"合格".equals(inspection.getConclusion())) {
                    throw badRequest("只有 FQC 合格的成品批次可以审核放行");
                }
                status = "已审核";
                releaseFlag = 1;
            } else if ("隔离".equals(action)) {
                if (!"不合格".equals(inspection.getConclusion())) {
                    throw badRequest("只有 FQC 不合格的成品批次可以执行隔离");
                }
                status = "已关闭";
            } else {
                throw badRequest("FQC 审核动作仅支持：放行、隔离");
            }
        } else if (Arrays.asList("放行", "暂缓放行", "拒放出货").contains(action)) {
            boolean criticalNg = hasCriticalNg(normalizedStage, inspectionId);
            if (criticalNg && !"拒放出货".equals(action)) {
                throw badRequest("OQC 存在关键项 NG，不能通过普通审核改为暂缓或放行");
            }
            conclusion = action;
            if ("放行".equals(action)) {
                if ("拒放出货".equals(inspection.getConclusion()) || criticalNg) {
                    throw badRequest("拒放出货结论不能通过普通审核放行，请完成独立让步审批");
                }
                status = "已审核";
                releaseFlag = 1;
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
        if ("IQC".equals(normalizedStage)) {
            if (releaseFlag == 1) {
                warehouseService.releaseQualityHolds(
                        "IQC",
                        inspection.getSourceNo(),
                        inspection.getSourceItemId(),
                        user.userId,
                        "IQC " + action + "，自动解除来料库存冻结");
            } else if ("隔离".equals(action)) {
                warehouseService.quarantineQualityHolds(
                        "IQC",
                        inspection.getSourceNo(),
                        inspection.getSourceItemId(),
                        user.userId,
                        "IQC 不合格，来料批次转入隔离");
            }
        } else if ("FQC".equals(normalizedStage)) {
            if (releaseFlag == 1) {
                warehouseService.releaseQualityHolds(
                        "FQC",
                        inspection.getSourceNo(),
                        inspection.getSourceItemId(),
                        user.userId,
                        "FQC 审核放行，解除对应成品批次冻结");
            } else if ("隔离".equals(action)) {
                warehouseService.quarantineQualityHolds(
                        "FQC",
                        inspection.getSourceNo(),
                        inspection.getSourceItemId(),
                        user.userId,
                        "FQC 审核不合格，对应成品批次转入隔离");
            }
        }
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

    @Transactional(readOnly = true)
    public List<QualityPlan> plans(String stage, String status) {
        return qualityMapper.plans(normalizeOptionalStage(stage), normalizePlanStatus(status));
    }

    @Transactional(readOnly = true)
    public QualityPlan plan(Long id) {
        return requiredPlan(id);
    }

    @Transactional(readOnly = true)
    public QualityPlan matchPlan(
            String stage,
            String materialCode,
            String productModel,
            String customerCode,
            String supplierCode,
            String process) {
        QualityPlan plan = qualityMapper.matchedPlan(
                normalizeStage(stage),
                trimToNull(materialCode),
                trimToNull(productModel),
                trimToNull(customerCode),
                trimToNull(supplierCode),
                trimToNull(process));
        return plan == null ? null : requiredPlan(plan.getId());
    }

    @Transactional
    public QualityPlan createPlan(
            QualityDtos.PlanSaveRequest request, CurrentUser user) {
        QualityPlan plan = planFrom(request);
        plan.setVersionNo(1);
        validatePlan(plan, request.items);
        if (qualityMapper.countPlanCodeVersion(plan.getPlanCode(), null) > 0) {
            throw conflict("方案编码已存在，请通过“新建版本”维护后续版本");
        }
        qualityMapper.insertPlan(plan, actor(user));
        insertPlanItems(plan.getId(), request.items, actor(user));
        return requiredPlan(plan.getId());
    }

    @Transactional
    public QualityPlan updatePlan(
            Long id,
            QualityDtos.PlanSaveRequest request,
            CurrentUser user) {
        QualityPlan existing = requiredPlan(id);
        if (!"DRAFT".equals(existing.getStatus())) {
            throw conflict("只有草稿方案可以修改，已生效方案请新建版本");
        }
        QualityPlan plan = planFrom(request);
        plan.setId(id);
        plan.setVersionNo(existing.getVersionNo());
        validatePlan(plan, request.items);
        boolean planCodeChanged = !plan.getPlanCode().equals(existing.getPlanCode());
        if (planCodeChanged
                && qualityMapper.countPlanCodeVersion(plan.getPlanCode(), id) > 0) {
            throw conflict("方案编码已存在");
        }
        qualityMapper.updatePlan(plan, actor(user));
        qualityMapper.deletePlanItems(id);
        insertPlanItems(id, request.items, actor(user));
        return requiredPlan(id);
    }

    @Transactional
    public QualityPlan createPlanVersion(Long id, CurrentUser user) {
        QualityPlan source = requiredPlan(id);
        QualityPlan version = copyPlan(source);
        version.setVersionNo(qualityMapper.nextPlanVersion(source.getPlanCode()));
        version.setStatus("DRAFT");
        version.setCurrent(0);
        qualityMapper.insertPlan(version, actor(user));
        for (QualityPlanItem sourceItem : source.getItems()) {
            qualityMapper.insertPlanItem(
                    version.getId(), copyPlanItem(sourceItem), actor(user));
        }
        return requiredPlan(version.getId());
    }

    @Transactional
    public QualityPlan activatePlan(Long id, CurrentUser user) {
        QualityPlan plan = requiredPlan(id);
        long activeItems = plan.getItems().stream()
                .filter(item -> Integer.valueOf(1).equals(item.getStatus()))
                .count();
        if (activeItems == 0) {
            throw badRequest("方案没有启用中的检验项目，不能生效");
        }
        qualityMapper.activatePlan(id, plan.getPlanCode(), actor(user));
        return requiredPlan(id);
    }

    @Transactional
    public QualityPlan retirePlan(Long id, CurrentUser user) {
        requiredPlan(id);
        qualityMapper.retirePlan(id, actor(user));
        return requiredPlan(id);
    }

    @Transactional
    public QualityInspectionDetail saveSample(
            String stage,
            Long inspectionId,
            Long itemId,
            QualityDtos.SampleRequest request,
            CurrentUser user) {
        String normalizedStage = normalizeStage(stage);
        QualityInspectionLock inspection = requiredLock(normalizedStage, inspectionId);
        if (TERMINAL_STATUSES.contains(inspection.getStatus())) {
            throw conflict("当前单据已完成判定，不能继续录入样品");
        }
        QualityInspectionItem item = requiredInspectionItem(
                normalizedStage, inspectionId, itemId);
        if (request.sampleNo > 100) {
            throw badRequest("单个检验项目最多录入 100 个样品");
        }

        QualitySample sample = new QualitySample();
        sample.setInspectionItemId(itemId);
        sample.setSampleNo(request.sampleNo);
        sample.setMeasuredValue(trimToNull(request.measuredValue));
        sample.setNumericValue(request.numericValue);
        sample.setManualResult(trimToNull(request.manualResult));
        sample.setDefectCode(trimToNull(request.defectCode));
        sample.setDefectQty(ErpSupport.decimal(request.defectQty));
        sample.setUnit(item.getUnit());
        sample.setRemark(trimToNull(request.remark));

        BigDecimal numericValue = request.numericValue;
        if (numericValue == null && "NUMERIC".equals(item.getValueType())
                && StringUtils.hasText(request.measuredValue)) {
            numericValue = parseDecimalOrNull(request.measuredValue);
        }
        sample.setNumericValue(numericValue);
        if ("NUMERIC".equals(item.getValueType())) {
            if (numericValue == null) {
                throw badRequest("数值型检验项目必须录入数值");
            }
            if (!StringUtils.hasText(sample.getMeasuredValue())) {
                sample.setMeasuredValue(numericValue.stripTrailingZeros().toPlainString());
            }
            sample.setAutoResult(autoResult(item, numericValue));
        } else if ("BOOLEAN".equals(item.getValueType())) {
            sample.setAutoResult(booleanResult(sample.getMeasuredValue()));
        }

        String effectiveResult = StringUtils.hasText(sample.getAutoResult())
                ? sample.getAutoResult() : sample.getManualResult();
        if (StringUtils.hasText(effectiveResult)
                && !Arrays.asList("OK", "NG").contains(effectiveResult)) {
            throw badRequest("样品判定结果仅支持 OK 或 NG");
        }
        if ("NG".equals(effectiveResult)) {
            if (!StringUtils.hasText(sample.getDefectCode())) {
                throw badRequest("样品判定为 NG 时必须选择缺陷代码");
            }
            validateDefectForStage(
                    normalizedStage,
                    sample.getDefectCode(),
                    sample.getDefectQty().signum() > 0
                            ? sample.getDefectQty() : BigDecimal.ONE);
            if (sample.getDefectQty().signum() <= 0) {
                sample.setDefectQty(BigDecimal.ONE);
            }
        } else {
            sample.setDefectCode(null);
            sample.setDefectQty(BigDecimal.ZERO);
        }

        qualityMapper.upsertSample(
                normalizedStage, inspectionId, itemId, sample, actor(user));
        List<QualitySample> samples =
                qualityMapper.itemSamples(normalizedStage, itemId);
        String aggregateResult = aggregateSampleResult(item, samples);
        String measuredSummary = samples.stream()
                .sorted((left, right) -> left.getSampleNo().compareTo(right.getSampleNo()))
                .map(value -> "#" + value.getSampleNo() + " "
                        + (StringUtils.hasText(value.getMeasuredValue())
                                ? value.getMeasuredValue() : "—")
                        + (StringUtils.hasText(value.getUnit()) ? value.getUnit() : ""))
                .collect(Collectors.joining("; "));

        List<QualitySample> ngSamples = samples.stream()
                .filter(value -> "NG".equals(effectiveSampleResult(value)))
                .collect(Collectors.toList());
        String primaryDefectCode = ngSamples.isEmpty()
                ? null : ngSamples.get(0).getDefectCode();
        BigDecimal defectQty = ngSamples.stream()
                .map(QualitySample::getDefectQty)
                .map(ErpSupport::decimal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        qualityMapper.updateItemFromSamples(
                normalizedStage,
                itemId,
                aggregateResult,
                trimToNull(measuredSummary),
                primaryDefectCode,
                defectQty,
                actor(user));
        qualityMapper.updateInspectionStatus(
                normalizedStage, inspectionId, "检验中", actor(user));
        qualityMapper.deleteDefectRecordForItem(
                normalizedStage, sourceTable(normalizedStage), itemId);

        if ("NG".equals(aggregateResult)) {
            item.setJudgeResult("NG");
            item.setDefectQty(defectQty);
            for (QualitySample ngSample : ngSamples) {
                item.setDefectCode(ngSample.getDefectCode());
                QualityDefectInfo defect = qualityMapper.defectInfo(ngSample.getDefectCode());
                if (defect == null) {
                    throw badRequest("缺陷代码不存在或已停用");
                }
                qualityMapper.upsertDefectRecord(
                        normalizedStage,
                        sourceTable(normalizedStage),
                        inspection,
                        item,
                        defect,
                        null,
                        null,
                        actor(user));
            }
        }
        return detail(normalizedStage, inspectionId);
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
        List<QualityInspectionItem> items =
                qualityMapper.inspectionItems(stage, id);
        Map<Long, List<QualitySample>> samplesByItem = new HashMap<>();
        for (QualitySample sample : qualityMapper.samples(stage, id)) {
            samplesByItem
                    .computeIfAbsent(sample.getInspectionItemId(), key -> new java.util.ArrayList<>())
                    .add(sample);
        }
        for (QualityInspectionItem item : items) {
            item.setSamples(samplesByItem.getOrDefault(
                    item.getId(), new java.util.ArrayList<>()));
        }
        detail.setItems(items);
        return detail;
    }

    private QualityInspectionLock requiredLock(String stage, Long id) {
        QualityInspectionLock inspection = qualityMapper.lockedInspection(stage, id);
        if (inspection == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "质检单据不存在");
        }
        return inspection;
    }

    private QualityInspectionItem requiredInspectionItem(
            String stage, Long inspectionId, Long itemId) {
        return qualityMapper.inspectionItems(stage, inspectionId).stream()
                .filter(candidate -> itemId.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "检验项目不存在"));
    }

    private QualityPlan requiredPlan(Long id) {
        QualityPlan plan = id == null ? null : qualityMapper.planById(id);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "检验方案不存在");
        }
        plan.setItems(qualityMapper.planItems(id));
        return plan;
    }

    private void validateSource(String stage, QualitySourceOption source) {
        if ("IQC".equals(stage) && !"POSTED".equals(source.getSourceStatus())) {
            throw badRequest("IQC 只允许关联已过账的采购到货单");
        }
        if ("OQC".equals(stage)
                && !Arrays.asList("DRAFT", "POSTED").contains(source.getSourceStatus())) {
            throw badRequest("来源单据状态不可用于当前检验环节");
        }
        if ("FQC".equals(stage) && !"POSTED".equals(source.getSourceStatus())) {
            throw badRequest("FQC 只允许关联已过账的生产完工记录");
        }
        if ("IPQC".equals(stage)
                && !Arrays.asList("RELEASED", "IN_PROGRESS", "COMPLETED")
                        .contains(source.getSourceStatus())) {
            throw badRequest("IPQC来源工单尚未下达");
        }
    }

    private QualityPlan planFrom(QualityDtos.PlanSaveRequest request) {
        QualityPlan plan = new QualityPlan();
        plan.setPlanCode(request.planCode.trim().toUpperCase(Locale.ROOT));
        plan.setPlanName(request.planName.trim());
        plan.setStage(normalizeStage(request.stage));
        plan.setMaterialCode(trimToNull(request.materialCode));
        plan.setProductModel(trimToNull(request.productModel));
        plan.setSupplierCode(trimToNull(request.supplierCode));
        plan.setCustomerCode(trimToNull(request.customerCode));
        plan.setProcess(trimToNull(request.process));
        plan.setSamplePlan(trimToNull(request.samplePlan));
        plan.setAqlPlan(trimToNull(request.aqlPlan));
        plan.setFrequency(trimToNull(request.frequency));
        plan.setEffectiveFrom(parseOptionalDate(request.effectiveFrom));
        plan.setEffectiveTo(parseOptionalDate(request.effectiveTo));
        plan.setRemark(trimToNull(request.remark));
        return plan;
    }

    private void validatePlan(
            QualityPlan plan, List<QualityDtos.PlanItemRequest> itemRequests) {
        if (plan.getEffectiveFrom() != null && plan.getEffectiveTo() != null
                && plan.getEffectiveFrom().after(plan.getEffectiveTo())) {
            throw badRequest("方案生效日期不能晚于失效日期");
        }
        if (itemRequests == null || itemRequests.isEmpty()) {
            throw badRequest("检验方案至少需要一个检验项目");
        }
        Set<String> itemCodes = new HashSet<>();
        for (QualityDtos.PlanItemRequest request : itemRequests) {
            QualityPlanItem item = planItemFrom(request);
            if (!itemCodes.add(item.getItemCode().toUpperCase(Locale.ROOT))) {
                throw badRequest("同一方案内的检验项目编码不能重复");
            }
            if (!Arrays.asList("TEXT", "NUMERIC", "BOOLEAN")
                    .contains(item.getValueType())) {
                throw badRequest("取值类型仅支持 TEXT、NUMERIC、BOOLEAN");
            }
            if ("NUMERIC".equals(item.getValueType())
                    && item.getLowerLimit() == null
                    && item.getUpperLimit() == null) {
                throw badRequest("数值型检验项目必须配置至少一个上下限");
            }
            if (!JUDGE_LEVELS.contains(item.getJudgeLevel())) {
                throw badRequest("判定级别仅支持：关键项、主要项、一般项");
            }
            if (item.getStatus() == null
                    || (item.getStatus() != 0 && item.getStatus() != 1)) {
                throw badRequest("检验项目启用状态不正确");
            }
            if (item.getLowerLimit() != null && item.getUpperLimit() != null
                    && item.getLowerLimit().compareTo(item.getUpperLimit()) > 0) {
                throw badRequest("检验项目下限不能大于上限");
            }
            if ("NUMERIC".equals(item.getValueType())
                    && item.getLowerLimit() == null && item.getUpperLimit() == null) {
                throw badRequest("数值型检验项目至少需要配置下限或上限");
            }
            if ("NUMERIC".equals(item.getValueType())
                    && (item.getSampleCount() == null || item.getSampleCount() < 1)) {
                throw badRequest("数值型检验项目的样品数量必须大于 0");
            }
        }
    }

    private void insertPlanItems(
            Long planId,
            List<QualityDtos.PlanItemRequest> requests,
            String actor) {
        for (QualityDtos.PlanItemRequest request : requests) {
            qualityMapper.insertPlanItem(planId, planItemFrom(request), actor);
        }
    }

    private QualityPlanItem planItemFrom(QualityDtos.PlanItemRequest request) {
        QualityPlanItem item = new QualityPlanItem();
        item.setItemCode(request.itemCode.trim().toUpperCase(Locale.ROOT));
        item.setItemName(request.itemName.trim());
        item.setMethodTool(trimToNull(request.methodTool));
        item.setStandardReq(trimToNull(request.standardReq));
        item.setValueType(request.valueType == null
                ? "TEXT" : request.valueType.trim().toUpperCase(Locale.ROOT));
        item.setLowerLimit(request.lowerLimit);
        item.setUpperLimit(request.upperLimit);
        item.setTargetValue(trimToNull(request.targetValue));
        item.setUnit(trimToNull(request.unit));
        item.setSampleCount(request.sampleCount == null ? 0 : request.sampleCount);
        item.setJudgeLevel(trimToNull(request.judgeLevel));
        item.setAqlPlan(trimToNull(request.aqlPlan));
        item.setFrequency(trimToNull(request.frequency));
        item.setSortNo(request.sortNo == null ? 0 : request.sortNo);
        item.setStatus(request.status == null ? 1 : request.status);
        item.setRemark(trimToNull(request.remark));
        return item;
    }

    private QualityPlan copyPlan(QualityPlan source) {
        QualityPlan target = new QualityPlan();
        target.setPlanCode(source.getPlanCode());
        target.setPlanName(source.getPlanName());
        target.setStage(source.getStage());
        target.setMaterialCode(source.getMaterialCode());
        target.setProductModel(source.getProductModel());
        target.setSupplierCode(source.getSupplierCode());
        target.setCustomerCode(source.getCustomerCode());
        target.setProcess(source.getProcess());
        target.setSamplePlan(source.getSamplePlan());
        target.setAqlPlan(source.getAqlPlan());
        target.setFrequency(source.getFrequency());
        target.setEffectiveFrom(source.getEffectiveFrom());
        target.setEffectiveTo(source.getEffectiveTo());
        target.setRemark(source.getRemark());
        return target;
    }

    private QualityPlanItem copyPlanItem(QualityPlanItem source) {
        QualityPlanItem target = new QualityPlanItem();
        target.setItemCode(source.getItemCode());
        target.setItemName(source.getItemName());
        target.setMethodTool(source.getMethodTool());
        target.setStandardReq(source.getStandardReq());
        target.setValueType(source.getValueType());
        target.setLowerLimit(source.getLowerLimit());
        target.setUpperLimit(source.getUpperLimit());
        target.setTargetValue(source.getTargetValue());
        target.setUnit(source.getUnit());
        target.setSampleCount(source.getSampleCount());
        target.setJudgeLevel(source.getJudgeLevel());
        target.setAqlPlan(source.getAqlPlan());
        target.setFrequency(source.getFrequency());
        target.setSortNo(source.getSortNo());
        target.setStatus(source.getStatus());
        target.setRemark(source.getRemark());
        return target;
    }

    private String normalizePlanStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!Arrays.asList("DRAFT", "ACTIVE", "RETIRED").contains(normalized)) {
            throw badRequest("方案状态仅支持 DRAFT、ACTIVE、RETIRED");
        }
        return normalized;
    }

    private Date parseOptionalDate(String value) {
        return StringUtils.hasText(value) ? ErpSupport.parseDate(value.trim()) : null;
    }

    private BigDecimal parseDecimalOrNull(String value) {
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String autoResult(QualityInspectionItem item, BigDecimal value) {
        if (item.getLowerLimit() == null && item.getUpperLimit() == null) {
            return null;
        }
        if (item.getLowerLimit() != null
                && value.compareTo(item.getLowerLimit()) < 0) {
            return "NG";
        }
        if (item.getUpperLimit() != null
                && value.compareTo(item.getUpperLimit()) > 0) {
            return "NG";
        }
        return "OK";
    }

    private String validateNumericSampleResult(
            QualityInspectionItem item,
            List<QualitySample> samples) {
        int required = item.getSampleCount() == null
                ? 1 : Math.max(item.getSampleCount(), 1);
        if (samples.size() < required) {
            throw badRequest(
                    "数值型检验项目需完成 " + required + " 个样品后方可判定");
        }
        boolean missingValue = samples.stream()
                .anyMatch(sample -> sample.getNumericValue() == null);
        if (missingValue) {
            throw badRequest("数值型检验项目存在未录入实测值的样品");
        }
        String result = aggregateSampleResult(item, samples);
        if (!StringUtils.hasText(result)) {
            throw badRequest("数值型检验项目尚未完成样品自动判定");
        }
        return result;
    }

    private boolean hasCriticalNg(String stage, Long inspectionId) {
        return qualityMapper.inspectionItems(stage, inspectionId).stream()
                .anyMatch(item -> "关键项".equals(item.getJudgeLevel())
                        && "NG".equals(item.getJudgeResult()));
    }

    private String booleanResult(String measuredValue) {
        if (!StringUtils.hasText(measuredValue)) {
            return null;
        }
        String normalized = measuredValue.trim().toUpperCase(Locale.ROOT);
        if (Arrays.asList("OK", "合格", "通过", "TRUE", "是").contains(normalized)) {
            return "OK";
        }
        if (Arrays.asList("NG", "不合格", "不通过", "FALSE", "否").contains(normalized)) {
            return "NG";
        }
        return null;
    }

    private String aggregateSampleResult(
            QualityInspectionItem item, List<QualitySample> samples) {
        if (samples.stream()
                .map(this::effectiveSampleResult)
                .anyMatch("NG"::equals)) {
            return "NG";
        }
        int required = item.getSampleCount() == null ? 0 : item.getSampleCount();
        if (samples.size() < required) {
            return null;
        }
        boolean allJudged = !samples.isEmpty() && samples.stream()
                .map(this::effectiveSampleResult)
                .allMatch(StringUtils::hasText);
        if (!allJudged) {
            return null;
        }
        return samples.stream()
                .map(this::effectiveSampleResult)
                .allMatch("OK"::equals) ? "OK" : null;
    }

    private String effectiveSampleResult(QualitySample sample) {
        return StringUtils.hasText(sample.getAutoResult())
                ? sample.getAutoResult() : sample.getManualResult();
    }

    private void validateDefectForStage(
            String stage, String defectCode, BigDecimal defectQty) {
        if (!StringUtils.hasText(defectCode) || ErpSupport.decimal(defectQty).signum() <= 0) {
            throw badRequest("判定 NG 时必须同时填写缺陷代码和不良数量");
        }
        QualityDefectInfo defect = qualityMapper.defectInfo(defectCode.trim());
        if (defect == null) {
            throw badRequest("缺陷代码不存在或已停用");
        }
        if (StringUtils.hasText(defect.getApplyStage())
                && !Arrays.asList(defect.getApplyStage().replace(" ", "").split(","))
                        .contains(stage)) {
            throw badRequest("缺陷代码不适用于当前检验环节");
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
