package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.purchase.PurchaseOrderReference;
import com.feitai.crm.model.purchase.PurchaseOrderView;
import com.feitai.crm.model.purchase.PurchaseReceiptView;
import com.feitai.crm.model.purchase.PurchaseSummary;
import com.feitai.crm.model.purchase.RequisitionView;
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
import org.springframework.web.bind.annotation.RequestParam;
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
    public PageResult<RequisitionView> requisitions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return purchaseService.requisitions(keyword, page, pageSize);
    }

    @PostMapping("/requisitions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:requisition')")
    public RequisitionView createRequisition(
            @Valid @RequestBody ErpDtos.RequisitionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createRequisition(request, user);
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('purchase:view')")
    public PageResult<PurchaseOrderView> purchaseOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return purchaseService.orders(keyword, page, pageSize);
    }

    @GetMapping("/orders/references")
    @PreAuthorize("hasAuthority('purchase:view')")
    public List<PurchaseOrderReference> purchaseOrderReferences(
            @RequestParam(required = false) String keyword) {
        return purchaseService.orderReferences(keyword);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:order')")
    public PurchaseOrderView createPurchaseOrder(
            @Valid @RequestBody ErpDtos.PurchaseOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createOrder(request, user);
    }

    @GetMapping("/receipts")
    @PreAuthorize("hasAuthority('purchase:view')")
    public PageResult<PurchaseReceiptView> receipts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return purchaseService.receipts(keyword, page, pageSize);
    }

    @PostMapping("/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('purchase:receipt')")
    public PurchaseReceiptView createReceipt(
            @Valid @RequestBody ErpDtos.ReceiptRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.createReceipt(request, user);
    }

    @PostMapping("/receipts/{id}/post")
    @PreAuthorize("hasAuthority('purchase:receipt-post')")
    public PurchaseReceiptView postReceipt(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return purchaseService.postReceipt(id, user);
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('purchase:view')")
    public PurchaseSummary summary() {
        return purchaseService.summary();
    }
}
