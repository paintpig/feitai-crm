package com.feitai.crm.service;

import java.sql.Date;
import java.util.List;
import java.util.function.Function;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ErpMasterMapper;
import com.feitai.crm.model.master.BomDetailView;
import com.feitai.crm.model.master.BomItemView;
import com.feitai.crm.model.master.BomView;
import com.feitai.crm.model.master.CustomerView;
import com.feitai.crm.model.master.MasterDataOverview;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.SupplierView;
import com.feitai.crm.model.master.UnitView;
import com.feitai.crm.model.master.WarehouseView;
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

    public MasterDataOverview overview() {
        return new MasterDataOverview(
                materials(),
                suppliers(),
                customers(),
                warehouses(),
                boms(),
                mapper.units(),
                mapper.categories());
    }

    public List<MaterialView> materials() {
        return mapper.materials();
    }

    @Transactional
    public MaterialView createMaterial(ErpDtos.MaterialRequest request) {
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
    public MaterialView updateMaterial(Long id, ErpDtos.MaterialRequest request) {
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

    public List<SupplierView> suppliers() {
        return mapper.suppliers();
    }

    public SupplierView createSupplier(ErpDtos.SupplierRequest request) {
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

    public SupplierView updateSupplier(Long id, ErpDtos.SupplierRequest request) {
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

    public List<CustomerView> customers() {
        return mapper.customers();
    }

    public CustomerView createCustomer(ErpDtos.CustomerRequest request) {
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

    public CustomerView updateCustomer(Long id, ErpDtos.CustomerRequest request) {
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

    public List<WarehouseView> warehouses() {
        return mapper.warehouses();
    }

    public WarehouseView createWarehouse(ErpDtos.WarehouseRequest request) {
        mapper.insertWarehouse(
                request.warehouseCode.trim(),
                request.warehouseName.trim(),
                request.managerName,
                request.address,
                request.status == null ? 1 : request.status);
        return warehouse(idOf(mapper.findWarehouseIdByCode(request.warehouseCode.trim())));
    }

    public WarehouseView updateWarehouse(Long id, ErpDtos.WarehouseRequest request) {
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

    public List<BomView> boms() {
        return mapper.boms();
    }

    public BomDetailView bom(Long id) {
        List<BomView> rows = mapper.bomHeader(id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOM不存在");
        }
        BomView header = rows.get(0);
        List<BomItemView> items = mapper.bomItems(id);
        return new BomDetailView(
                header.getId(),
                header.getBomCode(),
                header.getProductId(),
                header.getProductCode(),
                header.getProductName(),
                header.getVersionNo(),
                header.getStatus(),
                header.getEffectiveDate(),
                header.getRemark(),
                items);
    }

    @Transactional
    public BomDetailView createBom(ErpDtos.BomRequest request) {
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
    public BomDetailView updateBom(Long id, ErpDtos.BomRequest request) {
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

    private MaterialView material(Long id) {
        return unique(materials(), MaterialView::getId, id, "物料不存在");
    }

    private SupplierView supplier(Long id) {
        return unique(suppliers(), SupplierView::getId, id, "供应商不存在");
    }

    private CustomerView customer(Long id) {
        return unique(customers(), CustomerView::getId, id, "客户不存在");
    }

    private WarehouseView warehouse(Long id) {
        return unique(warehouses(), WarehouseView::getId, id, "仓库不存在");
    }

    private <T> T unique(
            List<T> rows,
            Function<T, Long> idGetter,
            Long id,
            String message) {
        for (T row : rows) {
            if (id.equals(idGetter.apply(row))) {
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
