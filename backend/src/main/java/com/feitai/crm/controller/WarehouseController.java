package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.warehouse.WarehouseAdjustment;
import com.feitai.crm.model.warehouse.WarehouseBalance;
import com.feitai.crm.model.warehouse.WarehouseBalanceOption;
import com.feitai.crm.model.warehouse.WarehouseCheck;
import com.feitai.crm.model.warehouse.WarehouseCheckDetail;
import com.feitai.crm.model.warehouse.WarehouseFreeze;
import com.feitai.crm.model.warehouse.WarehouseLocation;
import com.feitai.crm.model.warehouse.WarehouseOtherIo;
import com.feitai.crm.model.warehouse.WarehouseSummary;
import com.feitai.crm.model.warehouse.WarehouseTransfer;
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
import org.springframework.web.bind.annotation.RequestParam;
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
    public WarehouseSummary summary() {
        return warehouseService.summary();
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public PageResult<WarehouseBalance> balances(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.balances(page, pageSize, keyword);
    }

    @GetMapping("/balances/options")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<WarehouseBalanceOption> balanceOptions(
            @RequestParam(required = false) String keyword) {
        return warehouseService.balanceOptions(keyword);
    }

    @GetMapping("/locations")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public List<WarehouseLocation> locations() {
        return warehouseService.locations();
    }

    @PostMapping("/locations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:location')")
    public WarehouseLocation createLocation(
            @Valid @RequestBody ErpDtos.WarehouseLocationRequest request) {
        return warehouseService.createLocation(request);
    }

    @PutMapping("/locations/{id}")
    @PreAuthorize("hasAuthority('warehouse:location')")
    public WarehouseLocation updateLocation(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseLocationRequest request) {
        return warehouseService.updateLocation(id, request);
    }

    @GetMapping("/freezes")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public PageResult<WarehouseFreeze> freezes(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.freezes(page, pageSize, keyword);
    }

    @PostMapping("/freezes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:freeze')")
    public WarehouseFreeze freeze(
            @Valid @RequestBody ErpDtos.WarehouseFreezeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.freeze(request, user);
    }

    @PostMapping("/freezes/{id}/unfreeze")
    @PreAuthorize("hasAuthority('warehouse:freeze')")
    public WarehouseFreeze unfreeze(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseUnfreezeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.unfreeze(id, request, user);
    }

    @PostMapping("/freezes/{id}/quality-disposition")
    @PreAuthorize("hasAuthority('quality:approve')")
    public WarehouseFreeze disposeQualityHold(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseQualityDispositionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.disposeQualityHold(id, request, user);
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public PageResult<WarehouseTransfer> transfers(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.transfers(page, pageSize, keyword);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:transfer')")
    public WarehouseTransfer createTransfer(
            @Valid @RequestBody ErpDtos.WarehouseTransferRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createTransfer(request, user);
    }

    @PostMapping("/transfers/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:transfer-post')")
    public WarehouseTransfer postTransfer(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postTransfer(id, user);
    }

    @PostMapping("/transfers/{id}/reverse")
    @PreAuthorize("hasAuthority('warehouse:transfer-post')")
    public WarehouseTransfer reverseTransfer(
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
    public PageResult<WarehouseCheck> checks(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.checks(page, pageSize, keyword);
    }

    @GetMapping("/checks/{id}")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public WarehouseCheckDetail checkDetail(@PathVariable Long id) {
        return warehouseService.checkDetail(id);
    }

    @PostMapping("/checks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:check')")
    public WarehouseCheckDetail createCheck(
            @Valid @RequestBody ErpDtos.WarehouseCheckRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createCheck(request, user);
    }

    @PutMapping("/checks/{id}")
    @PreAuthorize("hasAuthority('warehouse:check')")
    public WarehouseCheckDetail saveCheck(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseCheckSaveRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.saveCheck(id, request, user);
    }

    @PostMapping("/checks/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:check-post')")
    public WarehouseCheckDetail postCheck(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postCheck(id, user);
    }

    @PostMapping("/checks/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:check')")
    public void cancelCheck(@PathVariable Long id) {
        warehouseService.cancelCheck(id);
    }

    @GetMapping("/other-io")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public PageResult<WarehouseOtherIo> otherIo(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.otherIo(page, pageSize, keyword);
    }

    @PostMapping("/other-io")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:other-io')")
    public WarehouseOtherIo createOtherIo(
            @Valid @RequestBody ErpDtos.WarehouseOtherIoRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createOtherIo(request, user);
    }

    @PostMapping("/other-io/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:other-io-post')")
    public WarehouseOtherIo postOtherIo(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postOtherIo(id, user);
    }

    @PostMapping("/other-io/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:other-io')")
    public void cancelOtherIo(@PathVariable Long id) {
        warehouseService.cancelOtherIo(id);
    }

    @GetMapping("/adjustments")
    @PreAuthorize("hasAuthority('warehouse:view')")
    public PageResult<WarehouseAdjustment> adjustments(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return warehouseService.adjustments(page, pageSize, keyword);
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('warehouse:adjustment')")
    public WarehouseAdjustment createAdjustment(
            @Valid @RequestBody ErpDtos.WarehouseAdjustRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.createAdjustment(request, user);
    }

    @PostMapping("/adjustments/{id}/post")
    @PreAuthorize("hasAuthority('warehouse:adjustment-post')")
    public WarehouseAdjustment postAdjustment(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return warehouseService.postAdjustment(id, user);
    }

    @PostMapping("/adjustments/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('warehouse:adjustment')")
    public void cancelAdjustment(@PathVariable Long id) {
        warehouseService.cancelAdjustment(id);
    }
}
