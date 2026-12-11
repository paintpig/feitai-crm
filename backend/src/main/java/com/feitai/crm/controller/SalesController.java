package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import javax.validation.Valid;

import com.feitai.crm.dto.ErpDtos;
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
    public List<Map<String, Object>> salesOrders() {
        return salesService.orders();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:edit')")
    public Map<String, Object> createSalesOrder(
            @Valid @RequestBody ErpDtos.SalesOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createOrder(request, user);
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasAuthority('sales:view')")
    public List<Map<String, Object>> deliveries() {
        return salesService.deliveries();
    }

    @PostMapping("/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:edit')")
    public Map<String, Object> createDelivery(
            @Valid @RequestBody ErpDtos.DeliveryRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createDelivery(request, user);
    }

    @PostMapping("/deliveries/{id}/post")
    @PreAuthorize("hasAuthority('sales:edit')")
    public Map<String, Object> postDelivery(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.postDelivery(id, user);
    }

    @GetMapping("/returns")
    @PreAuthorize("hasAuthority('sales:view')")
    public List<Map<String, Object>> salesReturns() {
        return salesService.returns();
    }

    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('sales:edit')")
    public Map<String, Object> createSalesReturn(
            @Valid @RequestBody ErpDtos.SalesReturnRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.createReturn(request, user);
    }

    @PostMapping("/returns/{id}/post")
    @PreAuthorize("hasAuthority('sales:edit')")
    public Map<String, Object> postSalesReturn(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return salesService.postReturn(id, user);
    }
}
