package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface SalesMapper {

    List<Map<String, Object>> orders();

    List<Map<String, Object>> deliveries();

    List<Map<String, Object>> returns();

    int insertSalesOrder(
            @Param("orderNo") String orderNo,
            @Param("customerId") Long customerId,
            @Param("orderDate") Date orderDate,
            @Param("deliveryDate") Date deliveryDate,
            @Param("totalAmount") BigDecimal totalAmount,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findSalesOrderIdByNo(@Param("orderNo") String orderNo);

    int insertSalesOrderItem(
            @Param("orderId") Long orderId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitPrice") BigDecimal unitPrice,
            @Param("amount") BigDecimal amount,
            @Param("remark") String remark);

    List<Map<String, Object>> orderForDelivery(@Param("orderId") Long orderId);

    List<Map<String, Object>> outstandingDeliveryItems(@Param("orderId") Long orderId);

    int insertDelivery(
            @Param("deliveryNo") String deliveryNo,
            @Param("orderId") Long orderId,
            @Param("customerId") Long customerId,
            @Param("deliveryDate") Date deliveryDate,
            @Param("warehouseId") Long warehouseId,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findDeliveryIdByNo(@Param("deliveryNo") String deliveryNo);

    int insertDeliveryItem(
            @Param("deliveryId") Long deliveryId,
            @Param("orderItemId") Long orderItemId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitPrice") BigDecimal unitPrice);

    List<Map<String, Object>> lockedDelivery(@Param("deliveryId") Long deliveryId);

    List<Map<String, Object>> deliveryItems(@Param("deliveryId") Long deliveryId);

    int addDeliveredQuantity(
            @Param("orderItemId") Long orderItemId,
            @Param("quantity") BigDecimal quantity);

    int postDelivery(@Param("deliveryId") Long deliveryId);

    Integer outstandingDeliveryItemCount(@Param("orderId") Long orderId);

    int updateOrderStatus(
            @Param("orderId") Long orderId,
            @Param("status") String status);

    List<Map<String, Object>> deliveryForReturn(@Param("deliveryId") Long deliveryId);

    List<Map<String, Object>> outstandingReturnItems(@Param("deliveryId") Long deliveryId);

    int insertReturn(
            @Param("returnNo") String returnNo,
            @Param("deliveryId") Long deliveryId,
            @Param("customerId") Long customerId,
            @Param("returnDate") Date returnDate,
            @Param("warehouseId") Long warehouseId,
            @Param("reason") String reason,
            @Param("createdBy") Long createdBy);

    Long findReturnIdByNo(@Param("returnNo") String returnNo);

    int insertReturnItem(
            @Param("returnId") Long returnId,
            @Param("deliveryItemId") Long deliveryItemId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitPrice") BigDecimal unitPrice);

    List<Map<String, Object>> lockedReturn(@Param("returnId") Long returnId);

    List<Map<String, Object>> returnItems(@Param("returnId") Long returnId);

    int addReturnedQuantity(
            @Param("deliveryItemId") Long deliveryItemId,
            @Param("quantity") BigDecimal quantity);

    int postReturn(@Param("returnId") Long returnId);

    BigDecimal currentStockCost(
            @Param("materialId") Long materialId,
            @Param("warehouseId") Long warehouseId);

    BigDecimal materialStandardCost(@Param("materialId") Long materialId);

    Integer activeCustomerCount(@Param("id") Long id);

    Integer activeMaterialCount(@Param("id") Long id);

    Integer activeWarehouseCount(@Param("id") Long id);
}
