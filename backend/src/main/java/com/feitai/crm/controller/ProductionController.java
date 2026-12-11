package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import javax.validation.Valid;

import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.ProductionService;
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
@RequestMapping("/api/erp/production")
public class ProductionController {

    private final ProductionService productionService;

    public ProductionController(ProductionService productionService) {
        this.productionService = productionService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('production:view')")
    public Map<String, Object> productionSummary() {
        return productionService.summary();
    }

    @GetMapping("/work-orders")
    @PreAuthorize("hasAuthority('production:view')")
    public List<Map<String, Object>> workOrders() {
        return productionService.workOrders();
    }

    @GetMapping("/work-orders/{id}")
    @PreAuthorize("hasAuthority('production:view')")
    public Map<String, Object> workOrder(@PathVariable Long id) {
        return productionService.detail(id);
    }

    @PostMapping("/work-orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('production:edit')")
    public Map<String, Object> createWorkOrder(
            @Valid @RequestBody ErpDtos.WorkOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.create(request, user);
    }

    @PostMapping("/work-orders/{id}/release")
    @PreAuthorize("hasAuthority('production:edit')")
    public Map<String, Object> releaseWorkOrder(@PathVariable Long id) {
        return productionService.release(id);
    }

    @PostMapping("/work-orders/{id}/issue")
    @PreAuthorize("hasAuthority('production:edit')")
    public Map<String, Object> issueWorkOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.issue(id, user);
    }

    @PostMapping("/work-orders/{id}/report")
    @PreAuthorize("hasAuthority('production:edit')")
    public Map<String, Object> reportWorkOrder(
            @PathVariable Long id,
            @RequestBody(required = false) ErpDtos.ProductionActionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.report(
                id,
                request == null ? new ErpDtos.ProductionActionRequest() : request,
                user);
    }

    @PostMapping("/work-orders/{id}/finish")
    @PreAuthorize("hasAuthority('production:edit')")
    public Map<String, Object> finishWorkOrder(
            @PathVariable Long id,
            @RequestBody(required = false) ErpDtos.ProductionActionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.finish(
                id,
                request == null ? new ErpDtos.ProductionActionRequest() : request,
                user);
    }
}
