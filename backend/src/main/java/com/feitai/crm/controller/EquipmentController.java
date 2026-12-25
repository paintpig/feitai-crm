package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.EquipmentDtos;
import com.feitai.crm.model.equipment.*;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.EquipmentService;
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
@RequestMapping("/api/erp/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('equipment:view')")
    public EquipmentSummary summary() {
        return equipmentService.summary();
    }

    @GetMapping("/references")
    @PreAuthorize("hasAuthority('equipment:view')")
    public EquipmentReferences references() {
        return equipmentService.references();
    }

    @GetMapping("/devices")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<EquipmentDevice> devices(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.devices(page, pageSize, keyword);
    }

    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:device')")
    public EquipmentDevice createDevice(
            @Valid @RequestBody EquipmentDtos.DeviceRequest request) {
        return equipmentService.createDevice(request);
    }

    @PutMapping("/devices/{id}")
    @PreAuthorize("hasAuthority('equipment:device')")
    public EquipmentDevice updateDevice(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.DeviceRequest request) {
        return equipmentService.updateDevice(id, request);
    }

    @GetMapping("/check-templates")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<CheckTemplate> checkTemplates(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String equipmentType) {
        return equipmentService.checkTemplates(equipmentId, equipmentType);
    }

    @GetMapping("/checks")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<CheckRecord> checks(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.checks(page, pageSize, keyword);
    }

    @PostMapping("/checks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:check')")
    public CheckRecord createCheck(
            @Valid @RequestBody EquipmentDtos.CheckRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createCheck(request, user);
    }

    @GetMapping("/downtimes")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<DowntimeRecord> downtimes(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.downtimes(page, pageSize, keyword);
    }

    @PostMapping("/downtimes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:downtime')")
    public DowntimeRecord createDowntime(
            @Valid @RequestBody EquipmentDtos.DowntimeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createDowntime(request, user);
    }

    @PostMapping("/downtimes/{id}/close")
    @PreAuthorize("hasAuthority('equipment:downtime')")
    public DowntimeRecord closeDowntime(@PathVariable Long id) {
        return equipmentService.closeDowntime(id);
    }

    @PostMapping("/downtimes/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:downtime')")
    public void cancelDowntime(@PathVariable Long id) {
        equipmentService.cancelDowntime(id);
    }

    @GetMapping("/maintenances")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<MaintenanceRecord> maintenances(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.maintenances(page, pageSize, keyword);
    }

    @PostMapping("/maintenances")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:maintenance')")
    public MaintenanceRecord createMaintenance(
            @Valid @RequestBody EquipmentDtos.MaintenanceRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createMaintenance(request, user);
    }

    @PostMapping("/maintenances/{id}/start")
    @PreAuthorize("hasAuthority('equipment:maintenance')")
    public MaintenanceRecord startMaintenance(@PathVariable Long id) {
        return equipmentService.startMaintenance(id);
    }

    @PostMapping("/maintenances/{id}/complete")
    @PreAuthorize("hasAuthority('equipment:maintenance')")
    public MaintenanceRecord completeMaintenance(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.MaintenanceCompleteRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.completeMaintenance(id, request, user);
    }

    @PostMapping("/maintenances/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:maintenance')")
    public void cancelMaintenance(@PathVariable Long id) {
        equipmentService.cancelMaintenance(id);
    }

    @GetMapping("/spare-parts")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<SparePart> spareParts(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.spareParts(page, pageSize, keyword);
    }

    @PostMapping("/spare-parts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:spare-part')")
    public SparePart createSparePart(
            @Valid @RequestBody EquipmentDtos.SparePartRequest request) {
        return equipmentService.createSparePart(request);
    }

    @PutMapping("/spare-parts/{id}")
    @PreAuthorize("hasAuthority('equipment:spare-part')")
    public SparePart updateSparePart(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.SparePartRequest request) {
        return equipmentService.updateSparePart(id, request);
    }

    @GetMapping("/spare-inventory")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<SpareInventoryLine> spareInventory(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.spareInventory(page, pageSize, keyword);
    }

    @GetMapping("/spare-inbounds")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<SpareInbound> spareInbounds(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.spareInbounds(page, pageSize, keyword);
    }

    @PostMapping("/spare-inbounds")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:spare-inbound')")
    public SpareInbound createSpareInbound(
            @Valid @RequestBody EquipmentDtos.SpareInboundRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createSpareInbound(request, user);
    }

    @PostMapping("/spare-inbounds/{id}/post")
    @PreAuthorize("hasAuthority('equipment:spare-inbound-post')")
    public SpareInbound postSpareInbound(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.postSpareInbound(id, user);
    }

    @PostMapping("/spare-inbounds/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:spare-inbound')")
    public void cancelSpareInbound(@PathVariable Long id) {
        equipmentService.cancelSpareInbound(id);
    }

    @GetMapping("/spare-issues")
    @PreAuthorize("hasAuthority('equipment:view')")
    public PageResult<SpareIssue> spareIssues(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return equipmentService.spareIssues(page, pageSize, keyword);
    }

    @PostMapping("/spare-issues")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:spare-issue')")
    public SpareIssue createSpareIssue(
            @Valid @RequestBody EquipmentDtos.SpareIssueRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createSpareIssue(request, user);
    }

    @PostMapping("/spare-issues/{id}/post")
    @PreAuthorize("hasAuthority('equipment:spare-issue-post')")
    public SpareIssue postSpareIssue(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.postSpareIssue(id, user);
    }

    @PostMapping("/spare-issues/{id}/reverse")
    @PreAuthorize("hasAuthority('equipment:spare-issue-post')")
    public SpareIssue reverseSpareIssue(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.reverseSpareIssue(id, user);
    }

    @PostMapping("/spare-issues/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:spare-issue')")
    public void cancelSpareIssue(@PathVariable Long id) {
        equipmentService.cancelSpareIssue(id);
    }
}
