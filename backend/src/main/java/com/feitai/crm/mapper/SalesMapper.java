package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.model.sales.SalesDeliveryForReturn;
import com.feitai.crm.model.sales.SalesDeliveryItem;
import com.feitai.crm.model.sales.SalesDeliveryLock;
import com.feitai.crm.model.sales.SalesDeliveryReference;
import com.feitai.crm.model.sales.SalesDeliveryView;
import com.feitai.crm.model.sales.SalesOrderForDelivery;
import com.feitai.crm.model.sales.SalesOrderReference;
import com.feitai.crm.model.sales.SalesOrderView;
import com.feitai.crm.model.sales.SalesOutstandingItem;
import com.feitai.crm.model.sales.SalesReturnItem;
import com.feitai.crm.model.sales.SalesReturnLock;
import com.feitai.crm.model.sales.SalesReturnOutstandingItem;
import com.feitai.crm.model.sales.SalesReturnView;
import com.feitai.crm.model.sales.SalesSummary;
import org.apache.ibatis.annotations.Param;

public interface SalesMapper {

    List<SalesOrderView> orders(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countOrders(@Param("keyword") String keyword);

    List<SalesDeliveryView> deliveries(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countDeliveries(@Param("keyword") String keyword);

    List<SalesReturnView> returns(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countReturns(@Param("keyword") String keyword);

    List<SalesOrderReference> orderReferences(@Param("keyword") String keyword);

    List<SalesDeliveryReference> deliveryReferences(@Param("keyword") String keyword);

    SalesSummary summary();

    SalesOrderView orderById(@Param("id") Long id);

    SalesDeliveryView deliveryById(@Param("id") Long id);

    SalesReturnView returnById(@Param("id") Long id);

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

    SalesOrderForDelivery orderForDelivery(@Param("orderId") Long orderId);

    List<SalesOutstandingItem> outstandingDeliveryItems(@Param("orderId") Long orderId);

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

    SalesDeliveryLock lockedDelivery(@Param("deliveryId") Long deliveryId);

    List<SalesDeliveryItem> deliveryItems(@Param("deliveryId") Long deliveryId);

    int addDeliveredQuantity(
            @Param("orderItemId") Long orderItemId,
            @Param("quantity") BigDecimal quantity);

    int postDelivery(@Param("deliveryId") Long deliveryId);

    Integer outstandingDeliveryItemCount(@Param("orderId") Long orderId);

    int updateOrderStatus(
            @Param("orderId") Long orderId,
            @Param("status") String status);

    SalesDeliveryForReturn deliveryForReturn(@Param("deliveryId") Long deliveryId);

    List<SalesReturnOutstandingItem> outstandingReturnItems(@Param("deliveryId") Long deliveryId);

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

    SalesReturnLock lockedReturn(@Param("returnId") Long returnId);

    List<SalesReturnItem> returnItems(@Param("returnId") Long returnId);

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
