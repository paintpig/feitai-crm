package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import javax.validation.Valid;

import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.WarehouseService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/erp/warehouse")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public Map<String, Object> summary() {
        return warehouseService.summary();
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> balances() {
        return warehouseService.balances();
    }

    @GetMapping("/locations")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> locations() {
        return warehouseService.locations();
    }

    @PostMapping("/locations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> createLocation(
            @Valid @RequestBody ErpDtos.WarehouseLocationRequest request) {
        return warehouseService.createLocation(request);
    }

    @PutMapping("/locations/{id}")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> updateLocation(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseLocationRequest request) {
        return warehouseService.updateLocation(id, request);
    }

    @GetMapping("/freezes")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> freezes() {
        return warehouseService.freezes();
    }

    @PostMapping("/freezes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> freeze(
            @Valid @RequestBody ErpDtos.WarehouseFreezeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.freeze(request, user);
    }

    @PostMapping("/freezes/{id}/unfreeze")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> unfreeze(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseUnfreezeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.unfreeze(id, request, user);
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> transfers() {
        return warehouseService.transfers();
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> createTransfer(
            @Valid @RequestBody ErpDtos.WarehouseTransferRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createTransfer(request, user);
    }

    @PostMapping("/transfers/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> postTransfer(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postTransfer(id, user);
    }

    @PostMapping("/transfers/{id}/reverse")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> reverseTransfer(
            @PathVariable Long id,
            @RequestBody(required = false) ErpDtos.WarehouseTransferReverseRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.reverseTransfer(
                id,
                request == null ? new ErpDtos.WarehouseTransferReverseRequest() : request,
                user);
    }

    @GetMapping("/checks")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> checks() {
        return warehouseService.checks();
    }

    @GetMapping("/checks/{id}")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public Map<String, Object> checkDetail(@PathVariable Long id) {
        return warehouseService.checkDetail(id);
    }

    @PostMapping("/checks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> createCheck(
            @Valid @RequestBody ErpDtos.WarehouseCheckRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createCheck(request, user);
    }

    @PutMapping("/checks/{id}")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> saveCheck(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseCheckSaveRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.saveCheck(id, request, user);
    }

    @PostMapping("/checks/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> postCheck(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postCheck(id, user);
    }

    @PostMapping("/checks/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public void cancelCheck(@PathVariable Long id) {
        warehouseService.cancelCheck(id);
    }

    @GetMapping("/other-io")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> otherIo() {
        return warehouseService.otherIo();
    }

    @PostMapping("/other-io")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> createOtherIo(
            @Valid @RequestBody ErpDtos.WarehouseOtherIoRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createOtherIo(request, user);
    }

    @PostMapping("/other-io/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> postOtherIo(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postOtherIo(id, user);
    }

    @PostMapping("/other-io/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public void cancelOtherIo(@PathVariable Long id) {
        warehouseService.cancelOtherIo(id);
    }

    @GetMapping("/adjustments")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<Map<String, Object>> adjustments() {
        return warehouseService.adjustments();
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> createAdjustment(
            @Valid @RequestBody ErpDtos.WarehouseAdjustRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createAdjustment(request, user);
    }

    @PostMapping("/adjustments/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public Map<String, Object> postAdjustment(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postAdjustment(id, user);
    }

    @PostMapping("/adjustments/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:edit')")
    public void cancelAdjustment(@PathVariable Long id) {
        warehouseService.cancelAdjustment(id);
    }
}
