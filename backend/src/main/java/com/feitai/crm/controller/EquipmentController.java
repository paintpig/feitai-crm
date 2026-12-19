package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import javax.validation.Valid;

import com.feitai.crm.dto.EquipmentDtos;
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
    public Map<String, Object> summary() {
        return equipmentService.summary();
    }

    @GetMapping("/references")
    @PreAuthorize("hasAuthority('equipment:view')")
    public Map<String, Object> references() {
        return equipmentService.references();
    }

    @GetMapping("/devices")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> devices() {
        return equipmentService.devices();
    }

    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createDevice(
            @Valid @RequestBody EquipmentDtos.DeviceRequest request) {
        return equipmentService.createDevice(request);
    }

    @PutMapping("/devices/{id}")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> updateDevice(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.DeviceRequest request) {
        return equipmentService.updateDevice(id, request);
    }

    @GetMapping("/check-templates")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> checkTemplates(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String equipmentType) {
        return equipmentService.checkTemplates(equipmentId, equipmentType);
    }

    @GetMapping("/checks")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> checks() {
        return equipmentService.checks();
    }

    @PostMapping("/checks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createCheck(
            @Valid @RequestBody EquipmentDtos.CheckRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createCheck(request, user);
    }

    @GetMapping("/downtimes")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> downtimes() {
        return equipmentService.downtimes();
    }

    @PostMapping("/downtimes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createDowntime(
            @Valid @RequestBody EquipmentDtos.DowntimeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createDowntime(request, user);
    }

    @PostMapping("/downtimes/{id}/close")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> closeDowntime(@PathVariable Long id) {
        return equipmentService.closeDowntime(id);
    }

    @PostMapping("/downtimes/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public void cancelDowntime(@PathVariable Long id) {
        equipmentService.cancelDowntime(id);
    }

    @GetMapping("/maintenances")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> maintenances() {
        return equipmentService.maintenances();
    }

    @PostMapping("/maintenances")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createMaintenance(
            @Valid @RequestBody EquipmentDtos.MaintenanceRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createMaintenance(request, user);
    }

    @PostMapping("/maintenances/{id}/start")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> startMaintenance(@PathVariable Long id) {
        return equipmentService.startMaintenance(id);
    }

    @PostMapping("/maintenances/{id}/complete")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> completeMaintenance(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.MaintenanceCompleteRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.completeMaintenance(id, request, user);
    }

    @PostMapping("/maintenances/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public void cancelMaintenance(@PathVariable Long id) {
        equipmentService.cancelMaintenance(id);
    }

    @GetMapping("/spare-parts")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> spareParts() {
        return equipmentService.spareParts();
    }

    @PostMapping("/spare-parts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createSparePart(
            @Valid @RequestBody EquipmentDtos.SparePartRequest request) {
        return equipmentService.createSparePart(request);
    }

    @PutMapping("/spare-parts/{id}")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> updateSparePart(
            @PathVariable Long id,
            @Valid @RequestBody EquipmentDtos.SparePartRequest request) {
        return equipmentService.updateSparePart(id, request);
    }

    @GetMapping("/spare-inventory")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> spareInventory() {
        return equipmentService.spareInventory();
    }

    @GetMapping("/spare-inbounds")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> spareInbounds() {
        return equipmentService.spareInbounds();
    }

    @PostMapping("/spare-inbounds")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createSpareInbound(
            @Valid @RequestBody EquipmentDtos.SpareInboundRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createSpareInbound(request, user);
    }

    @PostMapping("/spare-inbounds/{id}/post")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> postSpareInbound(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.postSpareInbound(id, user);
    }

    @PostMapping("/spare-inbounds/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public void cancelSpareInbound(@PathVariable Long id) {
        equipmentService.cancelSpareInbound(id);
    }

    @GetMapping("/spare-issues")
    @PreAuthorize("hasAuthority('equipment:view')")
    public List<Map<String, Object>> spareIssues() {
        return equipmentService.spareIssues();
    }

    @PostMapping("/spare-issues")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> createSpareIssue(
            @Valid @RequestBody EquipmentDtos.SpareIssueRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.createSpareIssue(request, user);
    }

    @PostMapping("/spare-issues/{id}/post")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> postSpareIssue(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.postSpareIssue(id, user);
    }

    @PostMapping("/spare-issues/{id}/reverse")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public Map<String, Object> reverseSpareIssue(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return equipmentService.reverseSpareIssue(id, user);
    }

    @PostMapping("/spare-issues/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('equipment:edit')")
    public void cancelSpareIssue(@PathVariable Long id) {
        equipmentService.cancelSpareIssue(id);
    }
}
