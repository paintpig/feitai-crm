package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;

import com.feitai.crm.service.InventoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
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
    public List<Map<String, Object>> inventory() {
        return inventoryService.list();
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('inventory:view')")
    public List<Map<String, Object>> inventoryLogs() {
        return inventoryService.logs();
    }

    @GetMapping("/material/{materialId}")
    @PreAuthorize("hasAuthority('inventory:view')")
    public List<Map<String, Object>> materialStock(@PathVariable Long materialId) {
        return inventoryService.materialStock(materialId);
    }
}
