package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {

    private final JdbcTemplate jdbc;
    private final InventoryService inventoryService;

    public PurchaseService(JdbcTemplate jdbc, InventoryService inventoryService) {
        this.jdbc = jdbc;
        this.inventoryService = inventoryService;
    }

    public List<Map<String, Object>> requisitions() {
        return jdbc.queryForList(
                "SELECT r.id, r.req_no AS reqNo, r.applicant_id AS applicantId, " +
                        "COALESCE(e.full_name, u.username, '未指定') AS applicantName, " +
                        "r.required_date AS requiredDate, r.status, r.remark, r.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM pur_requisition_item i WHERE i.requisition_id = r.id) AS itemCount " +
                        "FROM pur_requisition r LEFT JOIN hr_employee e ON e.id = r.applicant_id " +
                        "LEFT JOIN sys_user u ON u.employee_id = e.id AND u.deleted = 0 " +
                        "ORDER BY r.id DESC");
    }

    public List<Map<String, Object>> orders() {
        return jdbc.queryForList(
                "SELECT o.id, o.order_no AS orderNo, o.supplier_id AS supplierId, " +
                        "s.supplier_name AS supplierName, o.order_date AS orderDate, " +
                        "o.expected_date AS expectedDate, o.status, o.total_amount AS totalAmount, " +
                        "o.remark, o.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM pur_order_item i WHERE i.order_id = o.id) AS itemCount, " +
                        "(SELECT COALESCE(SUM(i.received_quantity), 0) FROM pur_order_item i " +
                        " WHERE i.order_id = o.id) AS receivedQuantity " +
                        "FROM pur_order o JOIN erp_supplier s ON s.id = o.supplier_id " +
                        "ORDER BY o.id DESC");
    }

    public List<Map<String, Object>> receipts() {
        return jdbc.queryForList(
                "SELECT r.id, r.receipt_no AS receiptNo, r.order_id AS orderId, " +
                        "o.order_no AS orderNo, r.supplier_id AS supplierId, " +
                        "s.supplier_name AS supplierName, r.receipt_date AS receiptDate, " +
                        "r.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "r.status, r.remark, r.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM pur_receipt_item i WHERE i.receipt_id = r.id) AS itemCount " +
                        "FROM pur_receipt r JOIN pur_order o ON o.id = r.order_id " +
                        "JOIN erp_supplier s ON s.id = r.supplier_id " +
                        "JOIN erp_warehouse w ON w.id = r.warehouse_id ORDER BY r.id DESC");
    }

    @Transactional
    public Map<String, Object> createRequisition(
            ErpDtos.RequisitionRequest request,
            CurrentUser user) {
        for (ErpDtos.DocumentItemRequest item : request.items) {
            requireMaterial(item.materialId);
        }
        Long applicantId = request.applicantId == null ? user.employeeId : request.applicantId;
        String documentNo = ErpSupport.documentNo("PR");
        jdbc.update(
                "INSERT INTO pur_requisition " +
                        "(req_no, applicant_id, required_date, status, remark, created_by) " +
                        "VALUES (?, ?, ?, 'SUBMITTED', ?, ?)",
                documentNo,
                applicantId,
                request.requiredDate == null ? null : ErpSupport.parseDate(request.requiredDate),
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM pur_requisition WHERE req_no = ?", documentNo);
        for (ErpDtos.DocumentItemRequest item : request.items) {
            jdbc.update(
                    "INSERT INTO pur_requisition_item (requisition_id, material_id, quantity, remark) " +
                            "VALUES (?, ?, ?, ?)",
                    id,
                    item.materialId,
                    item.quantity,
                    item.remark);
        }
        return row(requisitions(), "id", id, "采购申请保存失败");
    }

    @Transactional
    public Map<String, Object> createOrder(
            ErpDtos.PurchaseOrderRequest request,
            CurrentUser user) {
        requireSupplier(request.supplierId);
        BigDecimal total = BigDecimal.ZERO;
        for (ErpDtos.DocumentItemRequest item : request.items) {
            requireMaterial(item.materialId);
            total = total.add(item.quantity.multiply(ErpSupport.decimal(item.unitPrice)));
        }
        String documentNo = ErpSupport.documentNo("PO");
        jdbc.update(
                "INSERT INTO pur_order " +
                        "(order_no, supplier_id, order_date, expected_date, status, total_amount, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, 'APPROVED', ?, ?, ?)",
                documentNo,
                request.supplierId,
                ErpSupport.dateOrToday(request.orderDate),
                request.expectedDate == null ? null : ErpSupport.parseDate(request.expectedDate),
                total,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM pur_order WHERE order_no = ?", documentNo);
        for (ErpDtos.DocumentItemRequest item : request.items) {
            BigDecimal amount = item.quantity.multiply(ErpSupport.decimal(item.unitPrice));
            jdbc.update(
                    "INSERT INTO pur_order_item " +
                            "(order_id, material_id, quantity, received_quantity, unit_price, amount, remark) " +
                            "VALUES (?, ?, ?, 0, ?, ?, ?)",
                    id,
                    item.materialId,
                    item.quantity,
                    ErpSupport.decimal(item.unitPrice),
                    amount,
                    item.remark);
        }
        return row(orders(), "id", id, "采购订单保存失败");
    }

    @Transactional
    public Map<String, Object> createReceipt(
            ErpDtos.ReceiptRequest request,
            CurrentUser user) {
        Map<String, Object> order = row(
                jdbc.queryForList(
                        "SELECT id, supplier_id AS supplierId, status FROM pur_order WHERE id = ?",
                        request.orderId),
                "id",
                request.orderId,
                "采购订单不存在");
        if ("CANCELLED".equals(order.get("status")) || "CLOSED".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的采购订单不能到货");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, material_id AS materialId, (quantity - received_quantity) AS quantity, unit_price " +
                        "FROM pur_order_item WHERE order_id = ? AND (quantity - received_quantity) > 0 " +
                        "ORDER BY id",
                request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "采购订单已全部到货");
        }
        String documentNo = ErpSupport.documentNo("REC");
        jdbc.update(
                "INSERT INTO pur_receipt " +
                        "(receipt_no, order_id, supplier_id, receipt_date, warehouse_id, status, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, 'DRAFT', ?, ?)",
                documentNo,
                request.orderId,
                ((Number) order.get("supplierId")).longValue(),
                ErpSupport.dateOrToday(request.receiptDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM pur_receipt WHERE receipt_no = ?", documentNo);
        for (Map<String, Object> item : items) {
            jdbc.update(
                    "INSERT INTO pur_receipt_item " +
                            "(receipt_id, order_item_id, material_id, quantity, unit_price) " +
                            "VALUES (?, ?, ?, ?, ?)",
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    item.get("quantity"),
                    item.get("unit_price"));
        }
        return row(receipts(), "id", id, "采购到货单保存失败");
    }

    @Transactional
    public Map<String, Object> postReceipt(Long receiptId, CurrentUser user) {
        List<Map<String, Object>> receipts = jdbc.queryForList(
                "SELECT id, receipt_no AS receiptNo, order_id AS orderId, warehouse_id AS warehouseId, " +
                        "status FROM pur_receipt WHERE id = ? FOR UPDATE",
                receiptId);
        if (receipts.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "采购到货单不存在");
        }
        Map<String, Object> receipt = receipts.get(0);
        if (!"DRAFT".equals(receipt.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿到货单可以过账");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, order_item_id AS orderItemId, material_id AS materialId, quantity, " +
                        "unit_price AS unitPrice, batch_no AS batchNo, location_id AS locationId " +
                        "FROM pur_receipt_item WHERE receipt_id = ? ORDER BY id",
                receiptId);
        Long warehouseId = ((Number) receipt.get("warehouseId")).longValue();
        String receiptNo = String.valueOf(receipt.get("receiptNo"));
        for (Map<String, Object> item : items) {
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            Long materialId = ((Number) item.get("materialId")).longValue();
            inventoryService.changeStock(
                    materialId,
                    warehouseId,
                    nullableLong(item.get("locationId")),
                    (String) item.get("batchNo"),
                    quantity,
                    (BigDecimal) item.get("unitPrice"),
                    "PURCHASE_IN",
                    receiptNo,
                    receiptId,
                    user.userId,
                    "采购到货过账");
            jdbc.update(
                    "UPDATE pur_order_item SET received_quantity = received_quantity + ? WHERE id = ?",
                    quantity,
                    ((Number) item.get("orderItemId")).longValue());
        }
        jdbc.update("UPDATE pur_receipt SET status = 'POSTED' WHERE id = ?", receiptId);
        Long orderId = ((Number) receipt.get("orderId")).longValue();
        Integer outstanding = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pur_order_item WHERE order_id = ? AND received_quantity < quantity",
                Integer.class,
                orderId);
        jdbc.update(
                "UPDATE pur_order SET status = ? WHERE id = ?",
                outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED",
                orderId);
        return row(receipts(), "id", receiptId, "采购到货单不存在");
    }

    private void requireSupplier(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_supplier WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "供应商不存在或已停用");
        }
    }

    private void requireMaterial(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_material WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料不存在或已停用");
        }
    }

    private void requireWarehouse(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_warehouse WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仓库不存在或已停用");
        }
    }

    private Map<String, Object> row(
            List<Map<String, Object>> rows,
            String key,
            Long id,
            String message) {
        for (Map<String, Object> row : rows) {
            if (((Number) row.get(key)).longValue() == id) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private Long nullableLong(Object value) {
        return value == null || ((Number) value).longValue() == 0
                ? null
                : ((Number) value).longValue();
    }

    private Long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
