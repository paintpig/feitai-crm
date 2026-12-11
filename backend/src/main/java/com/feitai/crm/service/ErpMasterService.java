package com.feitai.crm.service;

import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ErpMasterService {

    private final JdbcTemplate jdbc;

    public ErpMasterService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("materials", materials());
        result.put("suppliers", suppliers());
        result.put("customers", customers());
        result.put("warehouses", warehouses());
        result.put("boms", boms());
        result.put("units", jdbc.queryForList(
                "SELECT unit_code AS unitCode, unit_name AS unitName, decimal_scale AS decimalScale " +
                        "FROM erp_unit WHERE status = 1 ORDER BY id"));
        result.put("categories", jdbc.queryForList(
                "SELECT id, parent_id AS parentId, category_code AS categoryCode, " +
                        "category_name AS categoryName, level_no AS levelNo " +
                        "FROM erp_material_category WHERE status = 1 ORDER BY category_code"));
        return result;
    }

    public List<Map<String, Object>> materials() {
        return jdbc.queryForList(
                "SELECT m.id, m.material_code AS materialCode, m.material_name AS materialName, " +
                        "m.specification, m.category_id AS categoryId, c.category_name AS categoryName, " +
                        "m.material_type AS materialType, m.unit_code AS unitCode, " +
                        "m.standard_cost AS standardCost, m.sale_price AS salePrice, " +
                        "m.safety_stock AS safetyStock, m.status, m.remark " +
                        "FROM erp_material m LEFT JOIN erp_material_category c ON c.id = m.category_id " +
                        "WHERE m.deleted = 0 ORDER BY m.material_code");
    }

    @Transactional
    public Map<String, Object> createMaterial(ErpDtos.MaterialRequest request) {
        validateMaterialReferences(request.categoryId, request.unitCode);
        jdbc.update(
                "INSERT INTO erp_material " +
                        "(material_code, material_name, specification, category_id, material_type, unit_code, " +
                        "standard_cost, sale_price, safety_stock, status, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
        return material(idOf("SELECT id FROM erp_material WHERE material_code = ? AND deleted = 0",
                request.materialCode.trim()));
    }

    @Transactional
    public Map<String, Object> updateMaterial(Long id, ErpDtos.MaterialRequest request) {
        require("SELECT id FROM erp_material WHERE id = ? AND deleted = 0", id, "物料不存在");
        validateMaterialReferences(request.categoryId, request.unitCode);
        jdbc.update(
                "UPDATE erp_material SET material_code = ?, material_name = ?, specification = ?, " +
                        "category_id = ?, material_type = ?, unit_code = ?, standard_cost = ?, " +
                        "sale_price = ?, safety_stock = ?, status = ?, remark = ? WHERE id = ?",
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
                request.remark,
                id);
        return material(id);
    }

    public void deleteMaterial(Long id) {
        require("SELECT id FROM erp_material WHERE id = ? AND deleted = 0", id, "物料不存在");
        Integer used = jdbc.queryForObject(
                "SELECT (SELECT COUNT(*) FROM erp_bom_item WHERE material_id = ?) + " +
                        "(SELECT COUNT(*) FROM inv_stock WHERE material_id = ? AND quantity <> 0)",
                Integer.class,
                id,
                id);
        if (used != null && used > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "物料已有BOM或库存，不能删除，可改为停用");
        }
        jdbc.update("UPDATE erp_material SET deleted = 1, status = 0 WHERE id = ?", id);
    }

    public List<Map<String, Object>> suppliers() {
        return jdbc.queryForList(
                "SELECT id, supplier_code AS supplierCode, supplier_name AS supplierName, " +
                        "contact_name AS contactName, mobile, email, address, status, remark " +
                        "FROM erp_supplier WHERE deleted = 0 ORDER BY supplier_code");
    }

    public Map<String, Object> createSupplier(ErpDtos.SupplierRequest request) {
        jdbc.update(
                "INSERT INTO erp_supplier " +
                        "(supplier_code, supplier_name, contact_name, mobile, email, address, status, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark);
        return supplier(idOf("SELECT id FROM erp_supplier WHERE supplier_code = ? AND deleted = 0",
                request.supplierCode.trim()));
    }

    public Map<String, Object> updateSupplier(Long id, ErpDtos.SupplierRequest request) {
        require("SELECT id FROM erp_supplier WHERE id = ? AND deleted = 0", id, "供应商不存在");
        jdbc.update(
                "UPDATE erp_supplier SET supplier_code = ?, supplier_name = ?, contact_name = ?, " +
                        "mobile = ?, email = ?, address = ?, status = ?, remark = ? WHERE id = ?",
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark,
                id);
        return supplier(id);
    }

    public void deleteSupplier(Long id) {
        require("SELECT id FROM erp_supplier WHERE id = ? AND deleted = 0", id, "供应商不存在");
        jdbc.update("UPDATE erp_supplier SET deleted = 1, status = 0 WHERE id = ?", id);
    }

    public List<Map<String, Object>> customers() {
        return jdbc.queryForList(
                "SELECT id, customer_code AS customerCode, customer_name AS customerName, " +
                        "contact_name AS contactName, mobile, email, address, " +
                        "credit_limit AS creditLimit, status, remark " +
                        "FROM erp_customer WHERE deleted = 0 ORDER BY customer_code");
    }

    public Map<String, Object> createCustomer(ErpDtos.CustomerRequest request) {
        jdbc.update(
                "INSERT INTO erp_customer " +
                        "(customer_code, customer_name, contact_name, mobile, email, address, " +
                        "credit_limit, status, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark);
        return customer(idOf("SELECT id FROM erp_customer WHERE customer_code = ? AND deleted = 0",
                request.customerCode.trim()));
    }

    public Map<String, Object> updateCustomer(Long id, ErpDtos.CustomerRequest request) {
        require("SELECT id FROM erp_customer WHERE id = ? AND deleted = 0", id, "客户不存在");
        jdbc.update(
                "UPDATE erp_customer SET customer_code = ?, customer_name = ?, contact_name = ?, " +
                        "mobile = ?, email = ?, address = ?, credit_limit = ?, status = ?, remark = ? " +
                        "WHERE id = ?",
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark,
                id);
        return customer(id);
    }

    public void deleteCustomer(Long id) {
        require("SELECT id FROM erp_customer WHERE id = ? AND deleted = 0", id, "客户不存在");
        jdbc.update("UPDATE erp_customer SET deleted = 1, status = 0 WHERE id = ?", id);
    }

    public List<Map<String, Object>> warehouses() {
        return jdbc.queryForList(
                "SELECT w.id, w.warehouse_code AS warehouseCode, w.warehouse_name AS warehouseName, " +
                        "w.manager_name AS managerName, w.address, w.status, " +
                        "(SELECT COUNT(*) FROM inv_stock s WHERE s.warehouse_id = w.id AND s.quantity <> 0) " +
                        "AS stockLineCount FROM erp_warehouse w WHERE w.deleted = 0 ORDER BY w.warehouse_code");
    }

    public Map<String, Object> createWarehouse(ErpDtos.WarehouseRequest request) {
        jdbc.update(
                "INSERT INTO erp_warehouse " +
                        "(warehouse_code, warehouse_name, manager_name, address, status) VALUES (?, ?, ?, ?, ?)",
                request.warehouseCode.trim(),
                request.warehouseName.trim(),
                request.managerName,
                request.address,
                request.status == null ? 1 : request.status);
        return warehouse(idOf("SELECT id FROM erp_warehouse WHERE warehouse_code = ? AND deleted = 0",
                request.warehouseCode.trim()));
    }

    public Map<String, Object> updateWarehouse(Long id, ErpDtos.WarehouseRequest request) {
        require("SELECT id FROM erp_warehouse WHERE id = ? AND deleted = 0", id, "仓库不存在");
        jdbc.update(
                "UPDATE erp_warehouse SET warehouse_code = ?, warehouse_name = ?, manager_name = ?, " +
                        "address = ?, status = ? WHERE id = ?",
                request.warehouseCode.trim(),
                request.warehouseName.trim(),
                request.managerName,
                request.address,
                request.status == null ? 1 : request.status,
                id);
        return warehouse(id);
    }

    public void deleteWarehouse(Long id) {
        require("SELECT id FROM erp_warehouse WHERE id = ? AND deleted = 0", id, "仓库不存在");
        Integer stock = jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_stock WHERE warehouse_id = ? AND quantity <> 0",
                Integer.class,
                id);
        if (stock != null && stock > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "仓库仍有库存，不能删除");
        }
        jdbc.update("UPDATE erp_warehouse SET deleted = 1, status = 0 WHERE id = ?", id);
    }

    public List<Map<String, Object>> boms() {
        return jdbc.queryForList(
                "SELECT b.id, b.bom_code AS bomCode, b.product_id AS productId, " +
                        "p.material_code AS productCode, p.material_name AS productName, " +
                        "b.version_no AS versionNo, b.status, b.effective_date AS effectiveDate, b.remark, " +
                        "(SELECT COUNT(*) FROM erp_bom_item i WHERE i.bom_id = b.id) AS itemCount " +
                        "FROM erp_bom b JOIN erp_material p ON p.id = b.product_id " +
                        "WHERE b.deleted = 0 ORDER BY b.bom_code");
    }

    public Map<String, Object> bom(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT b.id, b.bom_code AS bomCode, b.product_id AS productId, " +
                        "p.material_code AS productCode, p.material_name AS productName, " +
                        "b.version_no AS versionNo, b.status, b.effective_date AS effectiveDate, b.remark " +
                        "FROM erp_bom b JOIN erp_material p ON p.id = b.product_id " +
                        "WHERE b.id = ? AND b.deleted = 0",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOM不存在");
        }
        Map<String, Object> result = new LinkedHashMap<>(rows.get(0));
        result.put("items", jdbc.queryForList(
                "SELECT i.id, i.material_id AS materialId, m.material_code AS materialCode, " +
                        "m.material_name AS materialName, m.unit_code AS unitCode, " +
                        "i.quantity, i.loss_rate AS lossRate, i.sort_no AS sortNo " +
                        "FROM erp_bom_item i JOIN erp_material m ON m.id = i.material_id " +
                        "WHERE i.bom_id = ? ORDER BY i.sort_no, i.id",
                id));
        return result;
    }

    @Transactional
    public Map<String, Object> createBom(ErpDtos.BomRequest request) {
        validateBom(request);
        jdbc.update(
                "INSERT INTO erp_bom " +
                        "(bom_code, product_id, version_no, status, effective_date, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?)",
                request.bomCode.trim(),
                request.productId,
                StringUtils.hasText(request.versionNo) ? request.versionNo.trim() : "V1.0",
                StringUtils.hasText(request.status) ? request.status : "ACTIVE",
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : new Date(System.currentTimeMillis()),
                request.remark);
        Long id = idOf("SELECT id FROM erp_bom WHERE bom_code = ? AND deleted = 0", request.bomCode.trim());
        insertBomItems(id, request);
        return bom(id);
    }

    @Transactional
    public Map<String, Object> updateBom(Long id, ErpDtos.BomRequest request) {
        require("SELECT id FROM erp_bom WHERE id = ? AND deleted = 0", id, "BOM不存在");
        validateBom(request);
        jdbc.update(
                "UPDATE erp_bom SET bom_code = ?, product_id = ?, version_no = ?, status = ?, " +
                        "effective_date = ?, remark = ? WHERE id = ?",
                request.bomCode.trim(),
                request.productId,
                StringUtils.hasText(request.versionNo) ? request.versionNo.trim() : "V1.0",
                StringUtils.hasText(request.status) ? request.status : "ACTIVE",
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : null,
                request.remark,
                id);
        jdbc.update("DELETE FROM erp_bom_item WHERE bom_id = ?", id);
        insertBomItems(id, request);
        return bom(id);
    }

    public void deleteBom(Long id) {
        require("SELECT id FROM erp_bom WHERE id = ? AND deleted = 0", id, "BOM不存在");
        jdbc.update("UPDATE erp_bom SET deleted = 1, status = 'DISABLED' WHERE id = ?", id);
    }

    public Long defaultWarehouseId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM erp_warehouse WHERE deleted = 0 AND status = 1 ORDER BY id LIMIT 1",
                Long.class);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请先建立启用状态的仓库");
        }
        return rows.get(0);
    }

    public Long findActiveBom(Long productId) {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM erp_bom WHERE product_id = ? AND status = 'ACTIVE' AND deleted = 0 " +
                        "ORDER BY effective_date DESC, id DESC LIMIT 1",
                Long.class,
                productId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "该产品没有启用中的BOM");
        }
        return rows.get(0);
    }

    private void validateMaterialReferences(Long categoryId, String unitCode) {
        if (!StringUtils.hasText(unitCode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择计量单位");
        }
        require("SELECT id FROM erp_unit WHERE unit_code = ? AND status = 1", unitCode, "计量单位不存在");
        if (categoryId != null && categoryId > 0) {
            require("SELECT id FROM erp_material_category WHERE id = ? AND status = 1", categoryId, "物料分类不存在");
        }
    }

    private void validateBom(ErpDtos.BomRequest request) {
        require("SELECT id FROM erp_material WHERE id = ? AND deleted = 0", request.productId, "产品物料不存在");
        for (ErpDtos.BomItemRequest item : request.items) {
            require("SELECT id FROM erp_material WHERE id = ? AND deleted = 0", item.materialId, "BOM物料不存在");
        }
        long distinct = request.items.stream().map(item -> item.materialId).distinct().count();
        if (distinct != request.items.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "同一BOM中不能重复选择物料");
        }
    }

    private void insertBomItems(Long bomId, ErpDtos.BomRequest request) {
        for (ErpDtos.BomItemRequest item : request.items) {
            jdbc.update(
                    "INSERT INTO erp_bom_item (bom_id, material_id, quantity, loss_rate, sort_no) " +
                            "VALUES (?, ?, ?, ?, ?)",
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

    private void require(String sql, Object value, String message) {
        if (jdbc.queryForList(sql, value).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private Long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
        }
        return id;
    }
}
