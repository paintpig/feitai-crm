package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.model.master.BomItemView;
import com.feitai.crm.model.master.BomView;
import com.feitai.crm.model.master.CustomerView;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.SupplierView;
import com.feitai.crm.model.master.UnitView;
import com.feitai.crm.model.master.WarehouseView;
import org.apache.ibatis.annotations.Param;

public interface ErpMasterMapper {

    List<UnitView> units();

    List<MaterialCategory> categories();

    List<MaterialView> materials();

    int insertMaterial(
            @Param("materialCode") String materialCode,
            @Param("materialName") String materialName,
            @Param("specification") String specification,
            @Param("categoryId") Long categoryId,
            @Param("materialType") String materialType,
            @Param("unitCode") String unitCode,
            @Param("standardCost") BigDecimal standardCost,
            @Param("salePrice") BigDecimal salePrice,
            @Param("safetyStock") BigDecimal safetyStock,
            @Param("status") Integer status,
            @Param("remark") String remark);

    int updateMaterial(
            @Param("id") Long id,
            @Param("materialCode") String materialCode,
            @Param("materialName") String materialName,
            @Param("specification") String specification,
            @Param("categoryId") Long categoryId,
            @Param("materialType") String materialType,
            @Param("unitCode") String unitCode,
            @Param("standardCost") BigDecimal standardCost,
            @Param("salePrice") BigDecimal salePrice,
            @Param("safetyStock") BigDecimal safetyStock,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Long findMaterialIdByCode(@Param("materialCode") String materialCode);

    Long findMaterialId(@Param("id") Long id);

    Integer materialUsageCount(@Param("id") Long id);

    int deleteMaterial(@Param("id") Long id);

    List<SupplierView> suppliers();

    int insertSupplier(
            @Param("supplierCode") String supplierCode,
            @Param("supplierName") String supplierName,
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
            @Param("contactName") String contactName,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("address") String address,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Long findSupplierIdByCode(@Param("supplierCode") String supplierCode);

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

    List<WarehouseView> warehouses();

    int insertWarehouse(
            @Param("warehouseCode") String warehouseCode,
            @Param("warehouseName") String warehouseName,
            @Param("managerName") String managerName,
            @Param("address") String address,
            @Param("status") Integer status);

    int updateWarehouse(
            @Param("id") Long id,
            @Param("warehouseCode") String warehouseCode,
            @Param("warehouseName") String warehouseName,
            @Param("managerName") String managerName,
            @Param("address") String address,
            @Param("status") Integer status);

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
            @Param("remark") String remark);

    int updateBom(
            @Param("id") Long id,
            @Param("bomCode") String bomCode,
            @Param("productId") Long productId,
            @Param("versionNo") String versionNo,
            @Param("status") String status,
            @Param("effectiveDate") Date effectiveDate,
            @Param("remark") String remark);

    Long findBomIdByCode(@Param("bomCode") String bomCode);

    Long findBomId(@Param("id") Long id);

    int deleteBomItems(@Param("bomId") Long bomId);

    int insertBomItem(
            @Param("bomId") Long bomId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("lossRate") BigDecimal lossRate,
            @Param("sortNo") Integer sortNo);

    int deleteBom(@Param("id") Long id);

    Long defaultWarehouseId();

    Long activeBomId(@Param("productId") Long productId);

    Integer activeUnitCount(@Param("unitCode") String unitCode);

    Integer activeCategoryCount(@Param("categoryId") Long categoryId);

}
