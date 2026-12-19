package com.feitai.crm.controller;

import java.util.List;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.model.inventory.InventoryLogView;
import com.feitai.crm.model.inventory.InventoryStockView;
import com.feitai.crm.model.inventory.InventorySummary;
import com.feitai.crm.model.inventory.MaterialStockView;
import com.feitai.crm.service.InventoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/erp/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:view')")
    public PageResult<InventoryStockView> inventory(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return inventoryService.list(keyword, page, pageSize);
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('inventory:view')")
    public InventorySummary summary() {
        return inventoryService.summary();
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('inventory:view')")
    public PageResult<InventoryLogView> inventoryLogs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return inventoryService.logs(keyword, page, pageSize);
    }

    @GetMapping("/material/{materialId}")
    @PreAuthorize("hasAuthority('inventory:view')")
    public List<MaterialStockView> materialStock(@PathVariable Long materialId) {
        return inventoryService.materialStock(materialId);
    }
}
