package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.master.BomDetailView;
import com.feitai.crm.model.master.BomView;
import com.feitai.crm.model.master.CustomerMaterialView;
import com.feitai.crm.model.master.CustomerView;
import com.feitai.crm.model.master.MasterDataOverview;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialCodeProfile;
import com.feitai.crm.model.master.MaterialCodeResult;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.SupplierView;
import com.feitai.crm.model.master.WarehouseView;
import com.feitai.crm.service.ErpMasterService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/erp/master")
public class MasterDataController {

    private final ErpMasterService masterService;

    public MasterDataController(ErpMasterService masterService) {
        this.masterService = masterService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('master:view','purchase:view','production:view','sales:view','inventory:view','warehouse:view')")
    public MasterDataOverview overview() {
        return masterService.overview();
    }

    @GetMapping("/materials")
    @PreAuthorize("hasAnyAuthority('master:view','purchase:view','production:view','sales:view','inventory:view','warehouse:view')")
    public List<MaterialView> materials() {
        return masterService.materials();
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAnyAuthority('master:view','purchase:view','production:view','sales:view','inventory:view','warehouse:view')")
    public List<MaterialCategory> categories() {
        return masterService.categories();
    }

    @GetMapping("/material-code-profiles")
    @PreAuthorize("hasAnyAuthority('master:view','purchase:view','production:view','sales:view','inventory:view','warehouse:view')")
    public MaterialCodeProfile materialCodeProfile(@RequestParam Long categoryId) {
        return masterService.materialCodeProfile(categoryId);
    }

    @PostMapping("/material-code-preview")
    @PreAuthorize("hasAuthority('master:edit')")
    public MaterialCodeResult previewMaterialCode(
            @Valid @RequestBody ErpDtos.MaterialCodePreviewRequest request) {
        return masterService.previewMaterialCode(request);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public MaterialCategory createCategory(
            @Valid @RequestBody ErpDtos.MaterialCategoryRequest request) {
        return masterService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public MaterialCategory updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.MaterialCategoryRequest request) {
        return masterService.updateCategory(id, request);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteCategory(@PathVariable Long id) {
        masterService.deleteCategory(id);
    }

    @PostMapping("/materials")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public MaterialView createMaterial(@Valid @RequestBody ErpDtos.MaterialRequest request) {
        return masterService.createMaterial(request);
    }

    @PutMapping("/materials/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public MaterialView updateMaterial(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.MaterialRequest request) {
        return masterService.updateMaterial(id, request);
    }

    @DeleteMapping("/materials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteMaterial(@PathVariable Long id) {
        masterService.deleteMaterial(id);
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAnyAuthority('master:view','purchase:view')")
    public List<SupplierView> suppliers() {
        return masterService.suppliers();
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public SupplierView createSupplier(@Valid @RequestBody ErpDtos.SupplierRequest request) {
        return masterService.createSupplier(request);
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public SupplierView updateSupplier(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.SupplierRequest request) {
        return masterService.updateSupplier(id, request);
    }

    @DeleteMapping("/suppliers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteSupplier(@PathVariable Long id) {
        masterService.deleteSupplier(id);
    }

    @GetMapping("/customers")
    @PreAuthorize("hasAnyAuthority('master:view','sales:view')")
    public List<CustomerView> customers() {
        return masterService.customers();
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public CustomerView createCustomer(@Valid @RequestBody ErpDtos.CustomerRequest request) {
        return masterService.createCustomer(request);
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public CustomerView updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.CustomerRequest request) {
        return masterService.updateCustomer(id, request);
    }

    @DeleteMapping("/customers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteCustomer(@PathVariable Long id) {
        masterService.deleteCustomer(id);
    }

    @GetMapping("/customer-materials")
    @PreAuthorize("hasAnyAuthority('master:view','sales:view')")
    public List<CustomerMaterialView> customerMaterials() {
        return masterService.customerMaterials();
    }

    @PostMapping("/customer-materials")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public CustomerMaterialView createCustomerMaterial(
            @Valid @RequestBody ErpDtos.CustomerMaterialRequest request) {
        return masterService.createCustomerMaterial(request);
    }

    @PutMapping("/customer-materials/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public CustomerMaterialView updateCustomerMaterial(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.CustomerMaterialRequest request) {
        return masterService.updateCustomerMaterial(id, request);
    }

    @DeleteMapping("/customer-materials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteCustomerMaterial(@PathVariable Long id) {
        masterService.deleteCustomerMaterial(id);
    }

    @GetMapping("/warehouses")
    @PreAuthorize("hasAnyAuthority('master:view','inventory:view','warehouse:view','purchase:view','production:view','sales:view')")
    public List<WarehouseView> warehouses() {
        return masterService.warehouses();
    }

    @PostMapping("/warehouses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public WarehouseView createWarehouse(@Valid @RequestBody ErpDtos.WarehouseRequest request) {
        return masterService.createWarehouse(request);
    }

    @PutMapping("/warehouses/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public WarehouseView updateWarehouse(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.WarehouseRequest request) {
        return masterService.updateWarehouse(id, request);
    }

    @DeleteMapping("/warehouses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteWarehouse(@PathVariable Long id) {
        masterService.deleteWarehouse(id);
    }

    @GetMapping("/boms")
    @PreAuthorize("hasAnyAuthority('master:view','production:view')")
    public List<BomView> boms() {
        return masterService.boms();
    }

    @GetMapping("/boms/{id}")
    @PreAuthorize("hasAnyAuthority('master:view','production:view')")
    public BomDetailView bom(@PathVariable Long id) {
        return masterService.bom(id);
    }

    @PostMapping("/boms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('master:edit')")
    public BomDetailView createBom(@Valid @RequestBody ErpDtos.BomRequest request) {
        return masterService.createBom(request);
    }

    @PutMapping("/boms/{id}")
    @PreAuthorize("hasAuthority('master:edit')")
    public BomDetailView updateBom(
            @PathVariable Long id,
            @Valid @RequestBody ErpDtos.BomRequest request) {
        return masterService.updateBom(id, request);
    }

    @DeleteMapping("/boms/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('master:edit')")
    public void deleteBom(@PathVariable Long id) {
        masterService.deleteBom(id);
    }
}
