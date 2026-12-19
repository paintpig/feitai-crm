package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.PurchaseMapper;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {

    private final PurchaseMapper mapper;
    private final InventoryService inventoryService;

    public PurchaseService(PurchaseMapper mapper, InventoryService inventoryService) {
        this.mapper = mapper;
        this.inventoryService = inventoryService;
    }

    public List<Map<String, Object>> requisitions() {
        return mapper.requisitions();
    }

    public List<Map<String, Object>> orders() {
        return mapper.orders();
    }

    public List<Map<String, Object>> receipts() {
        return mapper.receipts();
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
        mapper.insertRequisition(
                documentNo,
                applicantId,
                request.requiredDate == null ? null : ErpSupport.parseDate(request.requiredDate),
                request.remark,
                user.userId);
        Long id = idOf(mapper.findRequisitionIdByNo(documentNo));
        for (ErpDtos.DocumentItemRequest item : request.items) {
            mapper.insertRequisitionItem(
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
        mapper.insertPurchaseOrder(
                documentNo,
                request.supplierId,
                ErpSupport.dateOrToday(request.orderDate),
                request.expectedDate == null ? null : ErpSupport.parseDate(request.expectedDate),
                total,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findPurchaseOrderIdByNo(documentNo));
        for (ErpDtos.DocumentItemRequest item : request.items) {
            BigDecimal amount = item.quantity.multiply(ErpSupport.decimal(item.unitPrice));
            mapper.insertPurchaseOrderItem(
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
                mapper.orderForReceipt(request.orderId),
                "id",
                request.orderId,
                "采购订单不存在");
        if ("CANCELLED".equals(order.get("status")) || "CLOSED".equals(order.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的采购订单不能到货");
        }
        requireWarehouse(request.warehouseId);
        List<Map<String, Object>> items = mapper.outstandingOrderItems(request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "采购订单已全部到货");
        }
        String documentNo = ErpSupport.documentNo("REC");
        mapper.insertReceipt(
                documentNo,
                request.orderId,
                ((Number) order.get("supplierId")).longValue(),
                ErpSupport.dateOrToday(request.receiptDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findReceiptIdByNo(documentNo));
        for (Map<String, Object> item : items) {
            mapper.insertReceiptItem(
                    id,
                    ((Number) item.get("id")).longValue(),
                    ((Number) item.get("materialId")).longValue(),
                    (BigDecimal) item.get("quantity"),
                    (BigDecimal) item.get("unitPrice"));
        }
        return row(receipts(), "id", id, "采购到货单保存失败");
    }

    @Transactional
    public Map<String, Object> postReceipt(Long receiptId, CurrentUser user) {
        List<Map<String, Object>> receipts = mapper.lockedReceipt(receiptId);
        if (receipts.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "采购到货单不存在");
        }
        Map<String, Object> receipt = receipts.get(0);
        if (!"DRAFT".equals(receipt.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿到货单可以过账");
        }
        List<Map<String, Object>> items = mapper.receiptItems(receiptId);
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
            mapper.addReceivedQuantity(
                    ((Number) item.get("orderItemId")).longValue(), quantity);
        }
        mapper.postReceipt(receiptId);
        Long orderId = ((Number) receipt.get("orderId")).longValue();
        Integer outstanding = mapper.outstandingReceiptItemCount(orderId);
        mapper.updateOrderStatus(
                orderId, outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED");
        return row(receipts(), "id", receiptId, "采购到货单不存在");
    }

    private void requireSupplier(Long id) {
        Integer count = mapper.activeSupplierCount(id);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "供应商不存在或已停用");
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

    private Long nullableLong(Object value) {
        return value == null || ((Number) value).longValue() == 0
                ? null
                : ((Number) value).longValue();
    }

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
