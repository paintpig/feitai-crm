package com.feitai.crm.service;

import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ErpMasterMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ErpMasterService {

    private final ErpMasterMapper mapper;

    public ErpMasterService(ErpMasterMapper mapper) {
        this.mapper = mapper;
    }

    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("materials", materials());
        result.put("suppliers", suppliers());
        result.put("customers", customers());
        result.put("warehouses", warehouses());
        result.put("boms", boms());
        result.put("units", mapper.units());
        result.put("categories", mapper.categories());
        return result;
    }

    public List<Map<String, Object>> materials() {
        return mapper.materials();
    }

    @Transactional
    public Map<String, Object> createMaterial(ErpDtos.MaterialRequest request) {
        validateMaterialReferences(request.categoryId, request.unitCode);
        mapper.insertMaterial(
                request.materialCode.trim(),
                request.materialName.trim(),
                request.specification,
                request.categoryId,
                request.materialType,
                request.unitCode,
                ErpSupport.decimal(request.standardCost),
                ErpSupport.decimal(request.salePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status,
                request.remark);
        return material(idOf(mapper.findMaterialIdByCode(request.materialCode.trim())));
    }

    @Transactional
    public Map<String, Object> updateMaterial(Long id, ErpDtos.MaterialRequest request) {
        require(mapper.findMaterialId(id), "物料不存在");
        validateMaterialReferences(request.categoryId, request.unitCode);
        mapper.updateMaterial(
                id,
                request.materialCode.trim(),
                request.materialName.trim(),
                request.specification,
                request.categoryId,
                request.materialType,
                request.unitCode,
                ErpSupport.decimal(request.standardCost),
                ErpSupport.decimal(request.salePrice),
                ErpSupport.decimal(request.safetyStock),
                request.status == null ? 1 : request.status,
                request.remark);
        return material(id);
    }

    public void deleteMaterial(Long id) {
        require(mapper.findMaterialId(id), "物料不存在");
        Integer used = mapper.materialUsageCount(id);
        if (used != null && used > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "物料已有BOM或库存，不能删除，可改为停用");
        }
        mapper.deleteMaterial(id);
    }

    public List<Map<String, Object>> suppliers() {
        return mapper.suppliers();
    }

    public Map<String, Object> createSupplier(ErpDtos.SupplierRequest request) {
        mapper.insertSupplier(
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark);
        return supplier(idOf(mapper.findSupplierIdByCode(request.supplierCode.trim())));
    }

    public Map<String, Object> updateSupplier(Long id, ErpDtos.SupplierRequest request) {
        require(mapper.findSupplierId(id), "供应商不存在");
        mapper.updateSupplier(
                id,
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark);
        return supplier(id);
    }

    public void deleteSupplier(Long id) {
        require(mapper.findSupplierId(id), "供应商不存在");
        mapper.deleteSupplier(id);
    }

    public List<Map<String, Object>> customers() {
        return mapper.customers();
    }

    public Map<String, Object> createCustomer(ErpDtos.CustomerRequest request) {
        mapper.insertCustomer(
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark);
        return customer(idOf(mapper.findCustomerIdByCode(request.customerCode.trim())));
    }

    public Map<String, Object> updateCustomer(Long id, ErpDtos.CustomerRequest request) {
        require(mapper.findCustomerId(id), "客户不存在");
        mapper.updateCustomer(
                id,
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark);
        return customer(id);
    }

    public void deleteCustomer(Long id) {
        require(mapper.findCustomerId(id), "客户不存在");
        mapper.deleteCustomer(id);
    }

    public List<Map<String, Object>> warehouses() {
        return mapper.warehouses();
    }

    public Map<String, Object> createWarehouse(ErpDtos.WarehouseRequest request) {
        mapper.insertWarehouse(
                request.warehouseCode.trim(),
                request.warehouseName.trim(),
                request.managerName,
                request.address,
                request.status == null ? 1 : request.status);
        return warehouse(idOf(mapper.findWarehouseIdByCode(request.warehouseCode.trim())));
    }

    public Map<String, Object> updateWarehouse(Long id, ErpDtos.WarehouseRequest request) {
        require(mapper.findWarehouseId(id), "仓库不存在");
        mapper.updateWarehouse(
                id,
                request.warehouseCode.trim(),
                request.warehouseName.trim(),
                request.managerName,
                request.address,
                request.status == null ? 1 : request.status);
        return warehouse(id);
    }

    public void deleteWarehouse(Long id) {
        require(mapper.findWarehouseId(id), "仓库不存在");
        Integer stock = mapper.warehouseStockCount(id);
        if (stock != null && stock > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "仓库仍有库存，不能删除");
        }
        mapper.deleteWarehouse(id);
    }

    public List<Map<String, Object>> boms() {
        return mapper.boms();
    }

    public Map<String, Object> bom(Long id) {
        List<Map<String, Object>> rows = mapper.bomHeader(id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOM不存在");
        }
        Map<String, Object> result = new LinkedHashMap<>(rows.get(0));
        result.put("items", mapper.bomItems(id));
        return result;
    }

    @Transactional
    public Map<String, Object> createBom(ErpDtos.BomRequest request) {
        validateBom(request);
        mapper.insertBom(
                request.bomCode.trim(),
                request.productId,
                StringUtils.hasText(request.versionNo) ? request.versionNo.trim() : "V1.0",
                StringUtils.hasText(request.status) ? request.status : "ACTIVE",
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : new Date(System.currentTimeMillis()),
                request.remark);
        Long id = idOf(mapper.findBomIdByCode(request.bomCode.trim()));
        insertBomItems(id, request);
        return bom(id);
    }

    @Transactional
    public Map<String, Object> updateBom(Long id, ErpDtos.BomRequest request) {
        require(mapper.findBomId(id), "BOM不存在");
        validateBom(request);
        mapper.updateBom(
                id,
                request.bomCode.trim(),
                request.productId,
                StringUtils.hasText(request.versionNo) ? request.versionNo.trim() : "V1.0",
                StringUtils.hasText(request.status) ? request.status : "ACTIVE",
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : null,
                request.remark);
        mapper.deleteBomItems(id);
        insertBomItems(id, request);
        return bom(id);
    }

    public void deleteBom(Long id) {
        require(mapper.findBomId(id), "BOM不存在");
        mapper.deleteBom(id);
    }

    public Long defaultWarehouseId() {
        Long id = mapper.defaultWarehouseId();
        if (id == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请先建立启用状态的仓库");
        }
        return id;
    }

    public Long findActiveBom(Long productId) {
        Long id = mapper.activeBomId(productId);
        if (id == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "该产品没有启用中的BOM");
        }
        return id;
    }

    private void validateMaterialReferences(Long categoryId, String unitCode) {
        if (!StringUtils.hasText(unitCode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择计量单位");
        }
        Integer unitCount = mapper.activeUnitCount(unitCode);
        if (unitCount == null || unitCount == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "计量单位不存在");
        }
        if (categoryId != null && categoryId > 0) {
            Integer categoryCount = mapper.activeCategoryCount(categoryId);
            if (categoryCount == null || categoryCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "物料分类不存在");
            }
        }
    }

    private void validateBom(ErpDtos.BomRequest request) {
        require(mapper.findMaterialId(request.productId), "产品物料不存在");
        for (ErpDtos.BomItemRequest item : request.items) {
            require(mapper.findMaterialId(item.materialId), "BOM物料不存在");
        }
        long distinct = request.items.stream().map(item -> item.materialId).distinct().count();
        if (distinct != request.items.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "同一BOM中不能重复选择物料");
        }
    }

    private void insertBomItems(Long bomId, ErpDtos.BomRequest request) {
        for (ErpDtos.BomItemRequest item : request.items) {
            mapper.insertBomItem(
                    bomId,
                    item.materialId,
                    item.quantity,
                    ErpSupport.decimal(item.lossRate),
                    item.sortNo == null ? 0 : item.sortNo);
        }
    }

    private Map<String, Object> material(Long id) {
        return unique(materials(), "id", id, "物料不存在");
    }

    private Map<String, Object> supplier(Long id) {
        return unique(suppliers(), "id", id, "供应商不存在");
    }

    private Map<String, Object> customer(Long id) {
        return unique(customers(), "id", id, "客户不存在");
    }

    private Map<String, Object> warehouse(Long id) {
        return unique(warehouses(), "id", id, "仓库不存在");
    }

    private Map<String, Object> unique(List<Map<String, Object>> rows, String key, Long id, String message) {
        for (Map<String, Object> row : rows) {
            if (((Number) row.get(key)).longValue() == id) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private void require(Object value, String message) {
        if (value == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
        }
        return id;
    }
}
