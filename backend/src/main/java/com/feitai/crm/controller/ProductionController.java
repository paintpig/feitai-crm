package com.feitai.crm.controller;

import javax.validation.Valid;
import java.util.List;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ProductionDtos;
import com.feitai.crm.model.production.ProductionConfiguration;
import com.feitai.crm.model.production.ProductionRouteView;
import com.feitai.crm.model.production.ProductionSourceOrderReference;
import com.feitai.crm.model.production.ProductionSummary;
import com.feitai.crm.model.production.ProductionTraceability;
import com.feitai.crm.model.production.WorkOrderDetail;
import com.feitai.crm.model.production.WorkOrderView;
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
import org.springframework.web.bind.annotation.RequestParam;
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
    public ProductionSummary productionSummary() {
        return productionService.summary();
    }

    @GetMapping("/configuration")
    @PreAuthorize("hasAuthority('production:view')")
    public ProductionConfiguration configuration() {
        return productionService.configuration();
    }

    @GetMapping("/source-orders")
    @PreAuthorize("hasAuthority('production:view')")
    public List<ProductionSourceOrderReference> sourceOrders(
            @RequestParam(required = false) String keyword) {
        return productionService.sourceOrders(keyword);
    }

    @GetMapping("/traceability")
    @PreAuthorize("hasAuthority('production:view')")
    public ProductionTraceability traceability(@RequestParam String batchNo) {
        return productionService.trace(batchNo);
    }

    @GetMapping("/traceability/raw-material")
    @PreAuthorize("hasAuthority('production:view')")
    public List<ProductionTraceability> rawMaterialTraceability(
            @RequestParam String batchNo) {
        return productionService.traceByRawMaterialBatch(batchNo);
    }

    @PostMapping("/routes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('production:route')")
    public ProductionRouteView createRoute(
            @Valid @RequestBody ProductionDtos.RouteRequest request) {
        return productionService.createRoute(request);
    }

    @GetMapping("/work-orders")
    @PreAuthorize("hasAuthority('production:view')")
    public PageResult<WorkOrderView> workOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return productionService.workOrders(keyword, page, pageSize);
    }

    @GetMapping("/work-orders/{id}")
    @PreAuthorize("hasAuthority('production:view')")
    public WorkOrderDetail workOrder(@PathVariable Long id) {
        return productionService.detail(id);
    }

    @PostMapping("/work-orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('production:work-order')")
    public WorkOrderDetail createWorkOrder(
            @Valid @RequestBody ProductionDtos.WorkOrderRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.create(request, user);
    }

    @PostMapping("/work-orders/{id}/release")
    @PreAuthorize("hasAuthority('production:release')")
    public WorkOrderDetail releaseWorkOrder(@PathVariable Long id) {
        return productionService.release(id);
    }

    @PostMapping("/work-orders/{id}/issue")
    @PreAuthorize("hasAuthority('production:issue')")
    public WorkOrderDetail issueWorkOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.issue(id, user);
    }

    @PostMapping("/work-orders/{id}/report")
    @PreAuthorize("hasAuthority('production:report')")
    public WorkOrderDetail reportWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ProductionDtos.ProductionActionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.report(
                id,
                request == null ? new ProductionDtos.ProductionActionRequest() : request,
                user);
    }

    @PostMapping("/work-orders/{id}/finish")
    @PreAuthorize("hasAuthority('production:finish')")
    public WorkOrderDetail finishWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ProductionDtos.ProductionActionRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return productionService.finish(
                id,
                request == null ? new ProductionDtos.ProductionActionRequest() : request,
                user);
    }
}
