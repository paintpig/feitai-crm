package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.model.master.BomItemView;
import com.feitai.crm.model.master.BomView;
import com.feitai.crm.model.master.CustomerMaterialView;
import com.feitai.crm.model.master.CustomerView;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.SupplierView;
import com.feitai.crm.model.master.UnitView;
import com.feitai.crm.model.master.WarehouseView;
import org.apache.ibatis.annotations.Param;

public interface ErpMasterMapper {

    List<UnitView> units();

    UnitView findActiveUnitById(@Param("id") Long id);

    UnitView findActiveUnitByCode(@Param("unitCode") String unitCode);

    List<MaterialCategory> categories();

    MaterialCategory findCategory(@Param("id") Long id);

    Long findCategoryIdByCode(
            @Param("categoryCode") String categoryCode,
            @Param("excludeId") Long excludeId);

    int insertCategory(@Param("request") ErpDtos.MaterialCategoryRequest request,
            @Param("levelNo") Integer levelNo);

    int updateCategory(
            @Param("id") Long id,
            @Param("request") ErpDtos.MaterialCategoryRequest request,
            @Param("levelNo") Integer levelNo);

    Integer categoryChildCount(@Param("id") Long id);

    Integer categoryMaterialCount(@Param("id") Long id);

    int deleteCategory(
            @Param("id") Long id,
            @Param("levelNo") Integer levelNo);

    List<MaterialView> materials();

    int insertMaterial(@Param("request") ErpDtos.MaterialRequest request);

    int updateMaterial(
            @Param("id") Long id,
            @Param("request") ErpDtos.MaterialRequest request);

    int syncMaterialCompatibility(@Param("id") Long id);

    Long findMaterialIdByCode(@Param("materialCode") String materialCode);

    Long findMaterialId(@Param("id") Long id);

    String findMaterialType(@Param("id") Long id);

    Integer materialUsageCount(@Param("id") Long id);

    int deleteMaterial(@Param("id") Long id);

    List<SupplierView> suppliers();

    int insertSupplier(
            @Param("supplierCode") String supplierCode,
            @Param("supplierName") String supplierName,
            @Param("materialCode") String materialCode,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("address") String address,
            @Param("status") Integer status,
            @Param("remark") String remark);

    int updateSupplier(
            @Param("id") Long id,
            @Param("supplierCode") String supplierCode,
            @Param("supplierName") String supplierName,
            @Param("materialCode") String materialCode,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("address") String address,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Long findSupplierIdByCode(@Param("supplierCode") String supplierCode);

    Long findActiveSupplierIdByCode(@Param("supplierCode") String supplierCode);

    Long findSupplierIdByMaterialCode(@Param("materialCode") String materialCode);

    Long findSupplierMaterialCodeOwner(
            @Param("materialCode") String materialCode,
            @Param("excludeId") Long excludeId);

    Long findSupplierId(@Param("id") Long id);

    int deleteSupplier(@Param("id") Long id);

    List<CustomerView> customers();

    int insertCustomer(
            @Param("customerCode") String customerCode,
            @Param("customerName") String customerName,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("address") String address,
            @Param("creditLimit") BigDecimal creditLimit,
            @Param("status") Integer status,
            @Param("remark") String remark);

    int updateCustomer(
            @Param("id") Long id,
            @Param("customerCode") String customerCode,
            @Param("customerName") String customerName,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("address") String address,
            @Param("creditLimit") BigDecimal creditLimit,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Long findCustomerIdByCode(@Param("customerCode") String customerCode);

    Long findCustomerId(@Param("id") Long id);

    int deleteCustomer(@Param("id") Long id);

    List<CustomerMaterialView> customerMaterials();

    int insertCustomerMaterial(
            @Param("request") ErpDtos.CustomerMaterialRequest request);

    int updateCustomerMaterial(
            @Param("id") Long id,
            @Param("request") ErpDtos.CustomerMaterialRequest request);

    Long findCustomerMaterialId(@Param("id") Long id);

    Long findCustomerMaterialIdByPartNo(
            @Param("customerId") Long customerId,
            @Param("customerPartNo") String customerPartNo);

    int deleteCustomerMaterial(@Param("id") Long id);

    List<WarehouseView> warehouses();

    int insertWarehouse(@Param("request") ErpDtos.WarehouseRequest request);

    int updateWarehouse(
            @Param("id") Long id,
            @Param("request") ErpDtos.WarehouseRequest request);

    Long findWarehouseIdByCode(@Param("warehouseCode") String warehouseCode);

    Long findWarehouseId(@Param("id") Long id);

    Integer warehouseStockCount(@Param("id") Long id);

    int deleteWarehouse(@Param("id") Long id);

    List<BomView> boms();

    List<BomView> bomHeader(@Param("id") Long id);

    List<BomItemView> bomItems(@Param("bomId") Long bomId);

    int insertBom(
            @Param("bomCode") String bomCode,
            @Param("productId") Long productId,
            @Param("versionNo") String versionNo,
            @Param("status") String status,
            @Param("effectiveDate") Date effectiveDate,
            @Param("baseOutputQuantity") BigDecimal baseOutputQuantity,
            @Param("processSpec") String processSpec,
            @Param("specialRequirement") String specialRequirement,
            @Param("remark") String remark);

    int updateBom(
            @Param("id") Long id,
            @Param("bomCode") String bomCode,
            @Param("productId") Long productId,
            @Param("versionNo") String versionNo,
            @Param("status") String status,
            @Param("effectiveDate") Date effectiveDate,
            @Param("baseOutputQuantity") BigDecimal baseOutputQuantity,
            @Param("processSpec") String processSpec,
            @Param("specialRequirement") String specialRequirement,
            @Param("remark") String remark);

    Long findBomIdByCode(@Param("bomCode") String bomCode);

    Long findBomId(@Param("id") Long id);

    int deleteBomItems(@Param("bomId") Long bomId);

    int insertBomItem(
            @Param("bomId") Long bomId,
            @Param("item") ErpDtos.BomItemRequest item);

    int deleteBom(@Param("id") Long id);

    Long defaultWarehouseId();

    Long activeBomId(@Param("productId") Long productId);

    Integer activeUnitCount(@Param("unitCode") String unitCode);

    Integer activeLeafCategoryCount(@Param("categoryId") Long categoryId);

}
