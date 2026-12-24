package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.model.purchase.PurchaseOrderForReceipt;
import com.feitai.crm.model.purchase.PurchaseOrderReference;
import com.feitai.crm.model.purchase.PurchaseOrderView;
import com.feitai.crm.model.purchase.PurchaseOutstandingItem;
import com.feitai.crm.model.purchase.PurchaseReceiptItem;
import com.feitai.crm.model.purchase.PurchaseReceiptLock;
import com.feitai.crm.model.purchase.PurchaseReceiptView;
import com.feitai.crm.model.purchase.PurchaseSummary;
import com.feitai.crm.model.purchase.RequisitionView;
import org.apache.ibatis.annotations.Param;

public interface PurchaseMapper {

    List<RequisitionView> requisitions(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countRequisitions(@Param("keyword") String keyword);

    List<PurchaseOrderView> orders(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countOrders(@Param("keyword") String keyword);

    List<PurchaseReceiptView> receipts(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset);

    long countReceipts(@Param("keyword") String keyword);

    List<PurchaseOrderReference> orderReferences(@Param("keyword") String keyword);

    PurchaseSummary summary();

    RequisitionView requisitionById(@Param("id") Long id);

    PurchaseOrderView orderById(@Param("id") Long id);

    PurchaseReceiptView receiptById(@Param("id") Long id);

    int insertRequisition(
            @Param("reqNo") String reqNo,
            @Param("applicantId") Long applicantId,
            @Param("requiredDate") Date requiredDate,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findRequisitionIdByNo(@Param("reqNo") String reqNo);

    int insertRequisitionItem(
            @Param("requisitionId") Long requisitionId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("remark") String remark);

    int insertPurchaseOrder(
            @Param("orderNo") String orderNo,
            @Param("supplierId") Long supplierId,
            @Param("orderDate") Date orderDate,
            @Param("expectedDate") Date expectedDate,
            @Param("totalAmount") BigDecimal totalAmount,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findPurchaseOrderIdByNo(@Param("orderNo") String orderNo);

    int insertPurchaseOrderItem(
            @Param("orderId") Long orderId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitPrice") BigDecimal unitPrice,
            @Param("amount") BigDecimal amount,
            @Param("remark") String remark);

    PurchaseOrderForReceipt orderForReceipt(@Param("orderId") Long orderId);

    List<PurchaseOutstandingItem> outstandingOrderItems(@Param("orderId") Long orderId);

    int insertReceipt(
            @Param("receiptNo") String receiptNo,
            @Param("orderId") Long orderId,
            @Param("supplierId") Long supplierId,
            @Param("receiptDate") Date receiptDate,
            @Param("warehouseId") Long warehouseId,
            @Param("remark") String remark,
            @Param("createdBy") Long createdBy);

    Long findReceiptIdByNo(@Param("receiptNo") String receiptNo);

    int insertReceiptItem(
            @Param("receiptId") Long receiptId,
            @Param("orderItemId") Long orderItemId,
            @Param("materialId") Long materialId,
            @Param("quantity") BigDecimal quantity,
            @Param("unitPrice") BigDecimal unitPrice);

    int updateReceiptItemBatch(
            @Param("id") Long id,
            @Param("batchNo") String batchNo);

    PurchaseReceiptLock lockedReceipt(@Param("receiptId") Long receiptId);

    List<PurchaseReceiptItem> receiptItems(@Param("receiptId") Long receiptId);

    int addReceivedQuantity(
            @Param("orderItemId") Long orderItemId,
            @Param("quantity") BigDecimal quantity);

    int postReceipt(@Param("receiptId") Long receiptId);

    Integer outstandingReceiptItemCount(@Param("orderId") Long orderId);

    int updateOrderStatus(
            @Param("orderId") Long orderId,
            @Param("status") String status);

    Integer activeSupplierCount(@Param("id") Long id);

    Integer activeMaterialCount(@Param("id") Long id);

    Integer activeWarehouseCount(@Param("id") Long id);
}
