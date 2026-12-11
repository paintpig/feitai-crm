package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import javax.validation.Valid;

import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.PurchaseService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/erp/purchase")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping("/requisitions")
    @PreAuthorize("hasAuthority('purchase:view')")
    public List<Map<String, Object>> requisitions() {
        return purchaseService.requisitions();
    }

    @PostMapping("/requisitions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:edit')")
    public Map<String, Object> createRequisition(
            @Valid @RequestBody ErpDtos.RequisitionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createRequisition(request, user);
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('purchase:view')")
    public List<Map<String, Object>> purchaseOrders() {
        return purchaseService.orders();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:edit')")
    public Map<String, Object> createPurchaseOrder(
            @Valid @RequestBody ErpDtos.PurchaseOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createOrder(request, user);
    }

    @GetMapping("/receipts")
    @PreAuthorize("hasAuthority('purchase:view')")
    public List<Map<String, Object>> receipts() {
        return purchaseService.receipts();
    }

    @PostMapping("/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:edit')")
    public Map<String, Object> createReceipt(
            @Valid @RequestBody ErpDtos.ReceiptRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createReceipt(request, user);
    }

    @PostMapping("/receipts/{id}/post")
    @PreAuthorize("hasAuthority('purchase:edit')")
    public Map<String, Object> postReceipt(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.postReceipt(id, user);
    }
}
