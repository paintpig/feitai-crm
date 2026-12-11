package com.feitai.crm.service;

import java.math.BigDecimal;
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
public class SalesService {

    private final JdbcTemplate jdbc;
    private final InventoryService inventoryService;

    public SalesService(JdbcTemplate jdbc, InventoryService inventoryService) {
        this.jdbc = jdbc;
        this.inventoryService = inventoryService;
    }

    public List<Map<String, Object>> orders() {
        return jdbc.queryForList(
                "SELECT o.id, o.order_no AS orderNo, o.customer_id AS customerId, " +
                        "c.customer_name AS customerName, o.order_date AS orderDate, " +
                        "o.delivery_date AS deliveryDate, o.status, o.total_amount AS totalAmount, " +
                        "o.remark, o.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM sal_order_item i WHERE i.order_id = o.id) AS itemCount, " +
                        "(SELECT COALESCE(SUM(i.delivered_quantity), 0) FROM sal_order_item i " +
                        " WHERE i.order_id = o.id) AS deliveredQuantity " +
                        "FROM sal_order o JOIN erp_customer c ON c.id = o.customer_id ORDER BY o.id DESC");
    }

    public List<Map<String, Object>> deliveries() {
        return jdbc.queryForList(
                "SELECT d.id, d.delivery_no AS deliveryNo, d.order_id AS orderId, o.order_no AS orderNo, " +
                        "d.customer_id AS customerId, c.customer_name AS customerName, " +
                        "d.delivery_date AS deliveryDate, d.warehouse_id AS warehouseId, " +
                        "w.warehouse_name AS warehouseName, d.status, d.remark, d.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM sal_delivery_item i WHERE i.delivery_id = d.id) AS itemCount " +
                        "FROM sal_delivery d JOIN sal_order o ON o.id = d.order_id " +
                        "JOIN erp_customer c ON c.id = d.customer_id " +
                        "JOIN erp_warehouse w ON w.id = d.warehouse_id ORDER BY d.id DESC");
    }

    public List<Map<String, Object>> returns() {
        return jdbc.queryForList(
                "SELECT r.id, r.return_no AS returnNo, r.delivery_id AS deliveryId, " +
                        "d.delivery_no AS deliveryNo, r.customer_id AS customerId, " +
                        "c.customer_name AS customerName, r.return_date AS returnDate, " +
                        "r.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "r.reason, r.status, r.created_at AS createdAt, " +
                        "(SELECT COUNT(*) FROM sal_return_item i WHERE i.return_id = r.id) AS itemCount " +
                        "FROM sal_return r JOIN sal_delivery d ON d.id = r.delivery_id " +
                        "JOIN erp_customer c ON c.id = r.customer_id " +
                        "JOIN erp_warehouse w ON w.id = r.warehouse_id ORDER BY r.id DESC");
    }

    @Transactional
    public Map<String, Object> createOrder(
            ErpDtos.SalesOrderRequest request,
            CurrentUser user) {
        requireCustomer(request.customerId);
        BigDecimal total = BigDecimal.ZERO;
        for (ErpDtos.DocumentItemRequest item : request.items) {
            requireMaterial(item.materialId);
            total = total.add(item.quantity.multiply(ErpSupport.decimal(item.unitPrice)));
        }
        String documentNo = ErpSupport.documentNo("SO");
        jdbc.update(
                "INSERT INTO sal_order " +
                        "(order_no, customer_id, order_date, delivery_date, status, total_amount, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, 'APPROVED', ?, ?, ?)",
                documentNo,
                request.customerId,
                ErpSupport.dateOrToday(request.orderDate),
                request.deliveryDate == null ? null : ErpSupport.parseDate(request.deliveryDate),
                total,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM sal_order WHERE order_no = ?", documentNo);
        for (ErpDtos.DocumentItemRequest item : request.items) {
            jdbc.update(
                    "INSERT INTO sal_order_item " +
                            "(order_id, material_id, quantity, delivered_quantity, unit_price, amount, remark) " +
                            "VALUES (?, ?, ?, 0, ?, ?, ?)",
                    id,
                    item.materialId,
                    item.quantity,
                    ErpSupport.decimal(item.unitPrice),
                    item.quantity.multiply(ErpSupport.decimal(item.unitPrice)),
                    item.remark);
        }
        return row(orders(), "id", id, "销售订单保存失败");
    }

    @Transactional
    public Map<String, Object> createDelivery(
            ErpDtos.DeliveryRequest request,
            CurrentUser user) {
        List<Map<String, Object>> orderRows = jdbc.queryForList(
                "SELECT id, customer_id AS customerId, status FROM sal_order WHERE id = ?",
                request.orderId);
        if (orderRows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售订单不存在");
        }
        Map<String, Object> order = orderRows.get(0);
        if ("CANCELLED".equals(order.get("status")) || "CLOSED".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的销售订单不能出库");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, material_id AS materialId, (quantity - delivered_quantity) AS quantity, " +
                        "unit_price AS unitPrice FROM sal_order_item " +
                        "WHERE order_id = ? AND (quantity - delivered_quantity) > 0 ORDER BY id",
                request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "销售订单已全部出库");
        }
        String documentNo = ErpSupport.documentNo("SD");
        jdbc.update(
                "INSERT INTO sal_delivery " +
                        "(delivery_no, order_id, customer_id, delivery_date, warehouse_id, status, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, 'DRAFT', ?, ?)",
                documentNo,
                request.orderId,
                ((Number) order.get("customerId")).longValue(),
                ErpSupport.dateOrToday(request.deliveryDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf("SELECT id FROM sal_delivery WHERE delivery_no = ?", documentNo);
        for (Map<String, Object> item : items) {
            jdbc.update(
                    "INSERT INTO sal_delivery_item " +
                            "(delivery_id, order_item_id, material_id, quantity, returned_quantity, unit_price) " +
                            "VALUES (?, ?, ?, ?, 0, ?)",
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    item.get("quantity"),
                    item.get("unitPrice"));
        }
        return row(deliveries(), "id", id, "销售出库单保存失败");
    }

    @Transactional
    public Map<String, Object> postDelivery(Long deliveryId, CurrentUser user) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, delivery_no AS deliveryNo, order_id AS orderId, " +
                        "warehouse_id AS warehouseId, status FROM sal_delivery WHERE id = ? FOR UPDATE",
                deliveryId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售出库单不存在");
        }
        Map<String, Object> delivery = rows.get(0);
        if (!"DRAFT".equals(delivery.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿出库单可以过账");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, order_item_id AS orderItemId, material_id AS materialId, quantity, " +
                        "unit_price AS unitPrice FROM sal_delivery_item WHERE delivery_id = ? ORDER BY id",
                deliveryId);
        Long warehouseId = ((Number) delivery.get("warehouseId")).longValue();
        String deliveryNo = String.valueOf(delivery.get("deliveryNo"));
        for (Map<String, Object> item : items) {
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            Long materialId = ((Number) item.get("materialId")).longValue();
            inventoryService.changeStock(
                    materialId,
                    warehouseId,
                    0L,
                    "",
                    quantity.negate(),
                    BigDecimal.ZERO,
                    "SALES_OUT",
                    deliveryNo,
                    deliveryId,
                    user.userId,
                    "销售出库");
            jdbc.update(
                    "UPDATE sal_order_item SET delivered_quantity = delivered_quantity + ? WHERE id = ?",
                    quantity,
                    ((Number) item.get("orderItemId")).longValue());
        }
        jdbc.update("UPDATE sal_delivery SET status = 'POSTED' WHERE id = ?", deliveryId);
        Long orderId = ((Number) delivery.get("orderId")).longValue();
        Integer outstanding = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sal_order_item WHERE order_id = ? AND delivered_quantity < quantity",
                Integer.class,
                orderId);
        jdbc.update(
                "UPDATE sal_order SET status = ? WHERE id = ?",
                outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED",
                orderId);
        return row(deliveries(), "id", deliveryId, "销售出库单不存在");
    }

    @Transactional
    public Map<String, Object> createReturn(
            ErpDtos.SalesReturnRequest request,
            CurrentUser user) {
        List<Map<String, Object>> deliveryRows = jdbc.queryForList(
                "SELECT id, customer_id AS customerId, status FROM sal_delivery WHERE id = ?",
                request.deliveryId);
        if (deliveryRows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售出库单不存在");
        }
        Map<String, Object> delivery = deliveryRows.get(0);
        if (!"POSTED".equals(delivery.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账出库单可以退货");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, material_id AS materialId, (quantity - returned_quantity) AS quantity, " +
                        "unit_price AS unitPrice FROM sal_delivery_item " +
                        "WHERE delivery_id = ? AND (quantity - returned_quantity) > 0 ORDER BY id",
                request.deliveryId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "该出库单已全部退货");
        }
        String documentNo = ErpSupport.documentNo("SR");
        jdbc.update(
                "INSERT INTO sal_return " +
                        "(return_no, delivery_id, customer_id, return_date, warehouse_id, reason, status, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'DRAFT', ?)",
                documentNo,
                request.deliveryId,
                ((Number) delivery.get("customerId")).longValue(),
                ErpSupport.dateOrToday(request.returnDate),
                request.warehouseId,
                request.reason,
                user.userId);
        Long id = idOf("SELECT id FROM sal_return WHERE return_no = ?", documentNo);
        for (Map<String, Object> item : items) {
            jdbc.update(
                    "INSERT INTO sal_return_item " +
                            "(return_id, delivery_item_id, material_id, quantity, unit_price) " +
                            "VALUES (?, ?, ?, ?, ?)",
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    item.get("quantity"),
                    item.get("unitPrice"));
        }
        return row(returns(), "id", id, "销售退货单保存失败");
    }

    @Transactional
    public Map<String, Object> postReturn(Long returnId, CurrentUser user) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, return_no AS returnNo, warehouse_id AS warehouseId, status " +
                        "FROM sal_return WHERE id = ? FOR UPDATE",
                returnId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售退货单不存在");
        }
        Map<String, Object> returnOrder = rows.get(0);
        if (!"DRAFT".equals(returnOrder.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿退货单可以过账");
        }
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT id, delivery_item_id AS deliveryItemId, material_id AS materialId, quantity, " +
                        "unit_price AS unitPrice FROM sal_return_item WHERE return_id = ? ORDER BY id",
                returnId);
        Long warehouseId = ((Number) returnOrder.get("warehouseId")).longValue();
        String returnNo = String.valueOf(returnOrder.get("returnNo"));
        for (Map<String, Object> item : items) {
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            Long materialId = ((Number) item.get("materialId")).longValue();
            inventoryService.changeStock(
                    materialId,
                    warehouseId,
                    0L,
                    "",
                    quantity,
                    currentCost(materialId, warehouseId),
                    "SALES_RETURN",
                    returnNo,
                    returnId,
                    user.userId,
                    "销售退货入库");
            jdbc.update(
                    "UPDATE sal_delivery_item SET returned_quantity = returned_quantity + ? WHERE id = ?",
                    quantity,
                    ((Number) item.get("deliveryItemId")).longValue());
        }
        jdbc.update("UPDATE sal_return SET status = 'POSTED' WHERE id = ?", returnId);
        return row(returns(), "id", returnId, "销售退货单不存在");
    }

    private BigDecimal currentCost(Long materialId, Long warehouseId) {
        List<BigDecimal> costs = jdbc.queryForList(
                "SELECT unit_cost FROM inv_stock WHERE material_id = ? AND warehouse_id = ? " +
                        "ORDER BY quantity DESC LIMIT 1",
                BigDecimal.class,
                materialId,
                warehouseId);
        if (!costs.isEmpty() && costs.get(0) != null) {
            return costs.get(0);
        }
        BigDecimal standard = jdbc.queryForObject(
                "SELECT standard_cost FROM erp_material WHERE id = ?", BigDecimal.class, materialId);
        return standard == null ? BigDecimal.ZERO : standard;
    }

    private void requireCustomer(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_customer WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "客户不存在或已停用");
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

    private Long idOf(String sql, Object value) {
        Long id = jdbc.queryForObject(sql, Long.class, value);
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
