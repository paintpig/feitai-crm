package com.feitai.crm.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.SalesMapper;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesService {

    private final SalesMapper mapper;
    private final InventoryService inventoryService;

    public SalesService(SalesMapper mapper, InventoryService inventoryService) {
        this.mapper = mapper;
        this.inventoryService = inventoryService;
    }

    public List<Map<String, Object>> orders() {
        return mapper.orders();
    }

    public List<Map<String, Object>> deliveries() {
        return mapper.deliveries();
    }

    public List<Map<String, Object>> returns() {
        return mapper.returns();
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
        mapper.insertSalesOrder(
                documentNo,
                request.customerId,
                ErpSupport.dateOrToday(request.orderDate),
                request.deliveryDate == null ? null : ErpSupport.parseDate(request.deliveryDate),
                total,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findSalesOrderIdByNo(documentNo));
        for (ErpDtos.DocumentItemRequest item : request.items) {
            mapper.insertSalesOrderItem(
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
        List<Map<String, Object>> orderRows = mapper.orderForDelivery(request.orderId);
        if (orderRows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售订单不存在");
        }
        Map<String, Object> order = orderRows.get(0);
        if ("CANCELLED".equals(order.get("status")) || "CLOSED".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的销售订单不能出库");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = mapper.outstandingDeliveryItems(request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "销售订单已全部出库");
        }
        String documentNo = ErpSupport.documentNo("SD");
        mapper.insertDelivery(
                documentNo,
                request.orderId,
                ((Number) order.get("customerId")).longValue(),
                ErpSupport.dateOrToday(request.deliveryDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findDeliveryIdByNo(documentNo));
        for (Map<String, Object> item : items) {
            mapper.insertDeliveryItem(
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    (BigDecimal) item.get("quantity"),
                    (BigDecimal) item.get("unitPrice"));
        }
        return row(deliveries(), "id", id, "销售出库单保存失败");
    }

    @Transactional
    public Map<String, Object> postDelivery(Long deliveryId, CurrentUser user) {
        List<Map<String, Object>> rows = mapper.lockedDelivery(deliveryId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售出库单不存在");
        }
        Map<String, Object> delivery = rows.get(0);
        if (!"DRAFT".equals(delivery.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿出库单可以过账");
        }
        List<Map<String, Object>> items = mapper.deliveryItems(deliveryId);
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
            mapper.addDeliveredQuantity(
                    ((Number) item.get("orderItemId")).longValue(), quantity);
        }
        mapper.postDelivery(deliveryId);
        Long orderId = ((Number) delivery.get("orderId")).longValue();
        Integer outstanding = mapper.outstandingDeliveryItemCount(orderId);
        mapper.updateOrderStatus(
                orderId, outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED");
        return row(deliveries(), "id", deliveryId, "销售出库单不存在");
    }

    @Transactional
    public Map<String, Object> createReturn(
            ErpDtos.SalesReturnRequest request,
            CurrentUser user) {
        List<Map<String, Object>> deliveryRows = mapper.deliveryForReturn(request.deliveryId);
        if (deliveryRows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售出库单不存在");
        }
        Map<String, Object> delivery = deliveryRows.get(0);
        if (!"POSTED".equals(delivery.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账出库单可以退货");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = mapper.outstandingReturnItems(request.deliveryId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "该出库单已全部退货");
        }
        String documentNo = ErpSupport.documentNo("SR");
        mapper.insertReturn(
                documentNo,
                request.deliveryId,
                ((Number) delivery.get("customerId")).longValue(),
                ErpSupport.dateOrToday(request.returnDate),
                request.warehouseId,
                request.reason,
                user.userId);
        Long id = idOf(mapper.findReturnIdByNo(documentNo));
        for (Map<String, Object> item : items) {
            mapper.insertReturnItem(
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    (BigDecimal) item.get("quantity"),
                    (BigDecimal) item.get("unitPrice"));
        }
        return row(returns(), "id", id, "销售退货单保存失败");
    }

    @Transactional
    public Map<String, Object> postReturn(Long returnId, CurrentUser user) {
        List<Map<String, Object>> rows = mapper.lockedReturn(returnId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "销售退货单不存在");
        }
        Map<String, Object> returnOrder = rows.get(0);
        if (!"DRAFT".equals(returnOrder.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿退货单可以过账");
        }
        List<Map<String, Object>> items = mapper.returnItems(returnId);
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
            mapper.addReturnedQuantity(
                    ((Number) item.get("deliveryItemId")).longValue(), quantity);
        }
        mapper.postReturn(returnId);
        return row(returns(), "id", returnId, "销售退货单不存在");
    }

    private BigDecimal currentCost(Long materialId, Long warehouseId) {
        BigDecimal cost = mapper.currentStockCost(materialId, warehouseId);
        if (cost != null) {
            return cost;
        }
        BigDecimal standard = mapper.materialStandardCost(materialId);
        return standard == null ? BigDecimal.ZERO : standard;
    }

    private void requireCustomer(Long id) {
        Integer count = mapper.activeCustomerCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "客户不存在或已停用");
        }
    }

    private void requireMaterial(Long id) {
        Integer count = mapper.activeMaterialCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料不存在或已停用");
        }
    }

    private void requireWarehouse(Long id) {
        Integer count = mapper.activeWarehouseCount(id);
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

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
