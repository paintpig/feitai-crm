package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.sales.SalesDeliveryReference;
import com.feitai.crm.model.sales.SalesDeliveryView;
import com.feitai.crm.model.sales.SalesOrderReference;
import com.feitai.crm.model.sales.SalesOrderView;
import com.feitai.crm.model.sales.SalesReturnView;
import com.feitai.crm.model.sales.SalesSummary;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.SalesService;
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
@RequestMapping("/api/erp/sales")
public class SalesController {

    private final SalesService salesService;

    public SalesController(SalesService salesService) {
        this.salesService = salesService;
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('sales:view')")
    public PageResult<SalesOrderView> salesOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return salesService.orders(keyword, page, pageSize);
    }

    @GetMapping("/orders/references")
    @PreAuthorize("hasAuthority('sales:view')")
    public List<SalesOrderReference> salesOrderReferences(
            @RequestParam(required = false) String keyword) {
        return salesService.orderReferences(keyword);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:order')")
    public SalesOrderView createSalesOrder(
            @Valid @RequestBody ErpDtos.SalesOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createOrder(request, user);
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasAuthority('sales:view')")
    public PageResult<SalesDeliveryView> deliveries(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return salesService.deliveries(keyword, page, pageSize);
    }

    @GetMapping("/deliveries/references")
    @PreAuthorize("hasAuthority('sales:view')")
    public List<SalesDeliveryReference> deliveryReferences(
            @RequestParam(required = false) String keyword) {
        return salesService.deliveryReferences(keyword);
    }

    @PostMapping("/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:delivery')")
    public SalesDeliveryView createDelivery(
            @Valid @RequestBody ErpDtos.DeliveryRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createDelivery(request, user);
    }

    @PostMapping("/deliveries/{id}/post")
    @PreAuthorize("hasAuthority('sales:delivery-post')")
    public SalesDeliveryView postDelivery(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.postDelivery(id, user);
    }

    @GetMapping("/returns")
    @PreAuthorize("hasAuthority('sales:view')")
    public PageResult<SalesReturnView> salesReturns(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return salesService.returns(keyword, page, pageSize);
    }

    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:return')")
    public SalesReturnView createSalesReturn(
            @Valid @RequestBody ErpDtos.SalesReturnRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createReturn(request, user);
    }

    @PostMapping("/returns/{id}/post")
    @PreAuthorize("hasAuthority('sales:return-post')")
    public SalesReturnView postSalesReturn(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.postReturn(id, user);
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('sales:view')")
    public SalesSummary summary() {
        return salesService.summary();
    }
}
