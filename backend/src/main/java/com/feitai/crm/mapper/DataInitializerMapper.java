package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.feitai.crm.model.access.LoginUser;
import org.apache.ibatis.annotations.Param;

public interface DataInitializerMapper {

    List<Long> findOrganizationIds(@Param("orgCode") String orgCode);

    int updateOrganization(
            @Param("id") Long id,
            @Param("orgName") String orgName,
            @Param("orgType") String orgType);

    int insertOrganization(
            @Param("parentId") Long parentId,
            @Param("orgCode") String orgCode,
            @Param("orgName") String orgName,
            @Param("orgType") String orgType);

    Long findOrganizationId(@Param("orgCode") String orgCode);

    Integer findOrganizationNextLevel(@Param("id") Long id);

    String findOrganizationPath(@Param("id") Long id);

    int updateOrganizationPath(
            @Param("id") Long id,
            @Param("treePath") String treePath,
            @Param("levelNo") Integer levelNo);

    Integer countPosition(@Param("positionCode") String positionCode);

    int insertPosition(
            @Param("positionCode") String positionCode,
            @Param("positionName") String positionName,
            @Param("jobLevel") String jobLevel);

    int upsertPermission(
            @Param("permissionCode") String permissionCode,
            @Param("permissionName") String permissionName,
            @Param("permissionType") String permissionType,
            @Param("routePath") String routePath,
            @Param("sortNo") Integer sortNo);

    Long findPermissionId(@Param("permissionCode") String permissionCode);

    int upsertChildPermission(
            @Param("parentId") Long parentId,
            @Param("permissionCode") String permissionCode,
            @Param("permissionName") String permissionName,
            @Param("permissionType") String permissionType,
            @Param("routePath") String routePath,
            @Param("sortNo") Integer sortNo);

    int disableLegacyCatalogGrants();

    int disableLegacyCatalog();

    Integer countRole(@Param("roleCode") String roleCode);

    int insertRole(
            @Param("roleCode") String roleCode,
            @Param("roleName") String roleName,
            @Param("remark") String remark);

    Long findRoleId(@Param("roleCode") String roleCode);

    int grantAllPermissions(@Param("roleId") Long roleId);

    Long findPositionId(@Param("positionCode") String positionCode);

    Integer countGrant(
            @Param("userId") Long userId,
            @Param("roleId") Long roleId);

    int insertGrant(
            @Param("userId") Long userId,
            @Param("roleId") Long roleId,
            @Param("companyId") Long companyId);

    List<Long> findAdminEmployees();

    int insertAdminEmployee();

    Long findAdminEmployeeId();

    Integer countEmployeeAssignment(@Param("employeeId") Long employeeId);

    int insertEmployeeAssignment(
            @Param("employeeId") Long employeeId,
            @Param("orgId") Long orgId,
            @Param("positionId") Long positionId);

    LoginUser findAdminUser();

    int insertAdminUser(
            @Param("employeeId") Long employeeId,
            @Param("passwordHash") String passwordHash);

    Long findAdminUserId();

    int updateAdminPassword(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash);

    Long findCategoryId(@Param("categoryCode") String categoryCode);

    Integer countCategory(@Param("categoryCode") String categoryCode);

    int insertCategory(
            @Param("categoryCode") String categoryCode,
            @Param("categoryName") String categoryName,
            @Param("levelNo") Integer levelNo);

    Integer countMaterial(@Param("materialCode") String materialCode);

    int insertMaterial(
            @Param("materialCode") String materialCode,
            @Param("materialName") String materialName,
            @Param("specification") String specification,
            @Param("categoryId") Long categoryId,
            @Param("materialType") String materialType,
            @Param("unitCode") String unitCode,
            @Param("standardCost") BigDecimal standardCost,
            @Param("salePrice") BigDecimal salePrice,
            @Param("safetyStock") BigDecimal safetyStock);

    Integer countSupplier(@Param("supplierCode") String supplierCode);

    int insertSupplier(
            @Param("supplierCode") String supplierCode,
            @Param("supplierName") String supplierName,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile);

    Integer countCustomer(@Param("customerCode") String customerCode);

    int insertCustomer(
            @Param("customerCode") String customerCode,
            @Param("customerName") String customerName,
            @Param("contactName") String contactName,
            @Param("mobile") String mobile);

    Integer countWarehouse(@Param("warehouseCode") String warehouseCode);

    int insertWarehouse(
            @Param("warehouseCode") String warehouseCode,
            @Param("warehouseName") String warehouseName,
            @Param("managerName") String managerName);

    Integer countLocation(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode);

    int insertLocation(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode,
            @Param("locationName") String locationName);

    Long findMaterialId(@Param("materialCode") String materialCode);

    Long findWarehouseId(@Param("warehouseCode") String warehouseCode);

    Integer countBom();

    int insertBom(@Param("productId") Long productId);

    Long findBomId();

    int insertBomItem(
            @Param("bomId") Long bomId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("lossRate") BigDecimal lossRate,
            @Param("sortNo") Integer sortNo);

    Integer countOpeningStock(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId);

    BigDecimal findStandardCost(@Param("materialId") Long materialId);

    int insertOpeningStock(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("quantity") BigDecimal quantity,
            @Param("cost") BigDecimal cost);

    int insertOpeningStockLog(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("quantity") BigDecimal quantity,
            @Param("cost") BigDecimal cost,
            @Param("adminUserId") Long adminUserId);

    List<Long> findWorkshopIds(@Param("workshopCode") String workshopCode);

    int insertWorkshop(
            @Param("workshopCode") String workshopCode,
            @Param("workshopName") String workshopName,
            @Param("orgId") Long orgId);

    Long findWorkshopId(@Param("workshopCode") String workshopCode);

    List<Long> findProductionLineIds(@Param("lineCode") String lineCode);

    int insertProductionLine(
            @Param("lineCode") String lineCode,
            @Param("lineName") String lineName,
            @Param("workshopId") Long workshopId);

    Long findProductionLineId(@Param("lineCode") String lineCode);

    Integer countEquipment(@Param("equipmentCode") String equipmentCode);

    int insertEquipment(
            @Param("equipmentCode") String equipmentCode,
            @Param("equipmentName") String equipmentName,
            @Param("equipmentType") String equipmentType,
            @Param("specification") String specification,
            @Param("cycleDays") Integer cycleDays,
            @Param("managerName") String managerName,
            @Param("workshopId") Long workshopId,
            @Param("lineId") Long lineId);

    Integer countSparePart(@Param("partCode") String partCode);

    Long findLocationId(
            @Param("warehouseId") Long warehouseId,
            @Param("locationCode") String locationCode);

    int insertSparePart(
            @Param("partCode") String partCode,
            @Param("partName") String partName,
            @Param("materialId") Long materialId,
            @Param("equipmentType") String equipmentType);

    int insertSpareStock(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("quantity") BigDecimal quantity,
            @Param("cost") BigDecimal cost);

    int insertSpareStockLog(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("quantity") BigDecimal quantity,
            @Param("cost") BigDecimal cost,
            @Param("adminUserId") Long adminUserId);
}
