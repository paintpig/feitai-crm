package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.QualityDtos;
import com.feitai.crm.model.quality.DefectPareto;
import com.feitai.crm.model.quality.QualityDefectCode;
import com.feitai.crm.model.quality.QualityDefectRecord;
import com.feitai.crm.model.quality.QualityInspectionDetail;
import com.feitai.crm.model.quality.QualityInspectionView;
import com.feitai.crm.model.quality.QualityPlan;
import com.feitai.crm.model.quality.QualityReferences;
import com.feitai.crm.model.quality.QualityStandardItem;
import com.feitai.crm.model.quality.QualitySummary;
import com.feitai.crm.model.quality.StagePassRate;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.QualityService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/erp/quality")
public class QualityController {

    private final QualityService qualityService;

    public QualityController(QualityService qualityService) {
        this.qualityService = qualityService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('quality:view')")
    public QualitySummary summary() {
        return qualityService.summary();
    }

    @GetMapping("/references")
    @PreAuthorize("hasAuthority('quality:view')")
    public QualityReferences references(
            @RequestParam String stage,
            @RequestParam(required = false) String keyword) {
        return qualityService.references(stage, keyword);
    }

    @GetMapping("/standards")
    @PreAuthorize("hasAuthority('quality:view')")
    public List<QualityStandardItem> standards(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String process,
            @RequestParam(required = false) Boolean activeOnly) {
        return qualityService.standards(stage, process, activeOnly);
    }

    @PostMapping("/standards")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('quality:standard')")
    public QualityStandardItem createStandard(
            @Valid @RequestBody QualityDtos.StandardItemRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.createStandard(request, user);
    }

    @PutMapping("/standards/{id}")
    @PreAuthorize("hasAuthority('quality:standard')")
    public QualityStandardItem updateStandard(
            @PathVariable Long id,
            @Valid @RequestBody QualityDtos.StandardItemRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.updateStandard(id, request, user);
    }

    @GetMapping("/plans")
    @PreAuthorize("hasAuthority('quality:view')")
    public List<QualityPlan> plans(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String status) {
        return qualityService.plans(stage, status);
    }

    @GetMapping("/plans/match")
    @PreAuthorize("hasAuthority('quality:view')")
    public QualityPlan matchPlan(
            @RequestParam String stage,
            @RequestParam(required = false) String materialCode,
            @RequestParam(required = false) String productModel,
            @RequestParam(required = false) String customerCode,
            @RequestParam(required = false) String supplierCode,
            @RequestParam(required = false) String process) {
        return qualityService.matchPlan(
                stage, materialCode, productModel,
                customerCode, supplierCode, process);
    }

    @GetMapping("/plans/{id}")
    @PreAuthorize("hasAuthority('quality:view')")
    public QualityPlan plan(@PathVariable Long id) {
        return qualityService.plan(id);
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('quality:plan')")
    public QualityPlan createPlan(
            @Valid @RequestBody QualityDtos.PlanSaveRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.createPlan(request, user);
    }

    @PutMapping("/plans/{id}")
    @PreAuthorize("hasAuthority('quality:plan')")
    public QualityPlan updatePlan(
            @PathVariable Long id,
            @Valid @RequestBody QualityDtos.PlanSaveRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.updatePlan(id, request, user);
    }

    @PostMapping("/plans/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('quality:plan')")
    public QualityPlan createPlanVersion(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.createPlanVersion(id, user);
    }

    @PostMapping("/plans/{id}/activate")
    @PreAuthorize("hasAuthority('quality:plan')")
    public QualityPlan activatePlan(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.activatePlan(id, user);
    }

    @PostMapping("/plans/{id}/retire")
    @PreAuthorize("hasAuthority('quality:plan')")
    public QualityPlan retirePlan(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.retirePlan(id, user);
    }

    @GetMapping("/defects")
    @PreAuthorize("hasAuthority('quality:view')")
    public List<QualityDefectCode> defects(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) Boolean activeOnly) {
        return qualityService.defects(stage, activeOnly);
    }

    @PostMapping("/defects")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('quality:standard')")
    public QualityDefectCode createDefect(
            @Valid @RequestBody QualityDtos.DefectCodeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.createDefect(request, user);
    }

    @PutMapping("/defects/{id}")
    @PreAuthorize("hasAuthority('quality:standard')")
    public QualityDefectCode updateDefect(
            @PathVariable Long id,
            @Valid @RequestBody QualityDtos.DefectCodeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.updateDefect(id, request, user);
    }

    @GetMapping("/inspections")
    @PreAuthorize("hasAuthority('quality:view')")
    public PageResult<QualityInspectionView> inspections(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return qualityService.inspections(stage, keyword, page, pageSize);
    }

    @GetMapping("/inspections/{stage}/{id}")
    @PreAuthorize("hasAuthority('quality:view')")
    public QualityInspectionDetail inspection(
            @PathVariable String stage,
            @PathVariable Long id) {
        return qualityService.inspection(stage, id);
    }

    @PostMapping("/inspections/{stage}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('quality:inspection')")
    public QualityInspectionDetail createInspection(
            @PathVariable String stage,
            @Valid @RequestBody QualityDtos.InspectionCreateRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.create(stage, request, user);
    }

    @PostMapping("/inspections/{stage}/{id}/judge/{itemId}")
    @PreAuthorize("hasAuthority('quality:inspection')")
    public QualityInspectionDetail judge(
            @PathVariable String stage,
            @PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody QualityDtos.JudgeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.judge(stage, id, itemId, request, user);
    }

    @PostMapping("/inspections/{stage}/{id}/items/{itemId}/samples")
    @PreAuthorize("hasAuthority('quality:inspection')")
    public QualityInspectionDetail saveSample(
            @PathVariable String stage,
            @PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody QualityDtos.SampleRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.saveSample(stage, id, itemId, request, user);
    }

    @PostMapping("/inspections/{stage}/{id}/conclude")
    @PreAuthorize("hasAuthority('quality:inspection')")
    public QualityInspectionDetail conclude(
            @PathVariable String stage,
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.conclude(stage, id, user);
    }

    @PostMapping("/inspections/{stage}/{id}/review")
    @PreAuthorize("hasAuthority('quality:approve')")
    public QualityInspectionDetail review(
            @PathVariable String stage,
            @PathVariable Long id,
            @Valid @RequestBody QualityDtos.DecisionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.review(stage, id, request, user);
    }

    @GetMapping("/defect-records")
    @PreAuthorize("hasAuthority('quality:view')")
    public PageResult<QualityDefectRecord> defectRecords(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return qualityService.defectRecords(stage, status, keyword, page, pageSize);
    }

    @PutMapping("/defect-records/{id}")
    @PreAuthorize("hasAuthority('quality:defect')")
    public QualityDefectRecord updateDefectRecord(
            @PathVariable Long id,
            @Valid @RequestBody QualityDtos.DefectDispositionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return qualityService.updateDefectRecord(id, request, user);
    }

    @GetMapping("/analytics/pass-rate")
    @PreAuthorize("hasAuthority('quality:view')")
    public List<StagePassRate> passRates() {
        return qualityService.passRates();
    }

    @GetMapping("/analytics/pareto")
    @PreAuthorize("hasAuthority('quality:view')")
    public List<DefectPareto> pareto(
            @RequestParam(required = false) Integer limit) {
        return qualityService.pareto(limit);
    }
}
