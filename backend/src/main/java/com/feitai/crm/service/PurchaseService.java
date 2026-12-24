package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.PurchaseMapper;
import com.feitai.crm.model.purchase.PurchaseOrderForReceipt;
import com.feitai.crm.model.purchase.PurchaseOrderReference;
import com.feitai.crm.model.purchase.PurchaseOrderView;
import com.feitai.crm.model.purchase.PurchaseOutstandingItem;
import com.feitai.crm.model.purchase.PurchaseReceiptItem;
import com.feitai.crm.model.purchase.PurchaseReceiptLock;
import com.feitai.crm.model.purchase.PurchaseReceiptView;
import com.feitai.crm.model.purchase.PurchaseSummary;
import com.feitai.crm.model.purchase.RequisitionView;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class PurchaseService {

    private final PurchaseMapper mapper;
    private final InventoryService inventoryService;

    public PurchaseService(PurchaseMapper mapper, InventoryService inventoryService) {
        this.mapper = mapper;
        this.inventoryService = inventoryService;
    }

    public PageResult<RequisitionView> requisitions(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = mapper.countRequisitions(search);
        return new PageResult<>(
                mapper.requisitions(search, pageSize, PageParams.offset(page, pageSize)),
                total,
                page,
                pageSize);
    }

    public PageResult<PurchaseOrderView> orders(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = mapper.countOrders(search);
        return new PageResult<>(
                mapper.orders(search, pageSize, PageParams.offset(page, pageSize)),
                total,
                page,
                pageSize);
    }

    public PageResult<PurchaseReceiptView> receipts(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = mapper.countReceipts(search);
        return new PageResult<>(
                mapper.receipts(search, pageSize, PageParams.offset(page, pageSize)),
                total,
                page,
                pageSize);
    }

    public List<PurchaseOrderReference> orderReferences(String keyword) {
        return mapper.orderReferences(searchPattern(keyword));
    }

    public PurchaseSummary summary() {
        return mapper.summary();
    }

    @Transactional
    public RequisitionView createRequisition(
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
        return required(mapper.requisitionById(id), "采购申请保存失败");
    }

    @Transactional
    public PurchaseOrderView createOrder(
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
        return required(mapper.orderById(id), "采购订单保存失败");
    }

    @Transactional
    public PurchaseReceiptView createReceipt(
            ErpDtos.ReceiptRequest request,
            CurrentUser user) {
        PurchaseOrderForReceipt order = required(
                mapper.orderForReceipt(request.orderId), "采购订单不存在");
        if ("CANCELLED".equals(order.getStatus()) || "CLOSED".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的采购订单不能到货");
        }
        requireWarehouse(request.warehouseId);
        List<PurchaseOutstandingItem> items = mapper.outstandingOrderItems(request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "采购订单已全部到货");
        }
        String documentNo = ErpSupport.documentNo("REC");
        mapper.insertReceipt(
                documentNo,
                request.orderId,
                order.getSupplierId(),
                ErpSupport.dateOrToday(request.receiptDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findReceiptIdByNo(documentNo));
        for (PurchaseOutstandingItem item : items) {
            mapper.insertReceiptItem(
                    id,
                    item.getId(),
                    item.getMaterialId(),
                    item.getQuantity(),
                    item.getUnitPrice());
        }
        return required(mapper.receiptById(id), "采购到货单保存失败");
    }

    @Transactional
    public PurchaseReceiptView postReceipt(Long receiptId, CurrentUser user) {
        PurchaseReceiptLock receipt = required(
                mapper.lockedReceipt(receiptId), "采购到货单不存在");
        if (!"DRAFT".equals(receipt.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿到货单可以过账");
        }
        List<PurchaseReceiptItem> items = mapper.receiptItems(receiptId);
        Long warehouseId = receipt.getWarehouseId();
        String receiptNo = receipt.getReceiptNo();
        int lineNo = 0;
        for (PurchaseReceiptItem item : items) {
            lineNo++;
            BigDecimal quantity = item.getQuantity();
            Long materialId = item.getMaterialId();
            String batchNo = StringUtils.hasText(item.getBatchNo())
                    ? item.getBatchNo().trim()
                    : receiptNo + "-" + String.format("%03d", lineNo);
            mapper.updateReceiptItemBatch(item.getId(), batchNo);
            inventoryService.increaseStockWithQualityHold(
                    materialId,
                    warehouseId,
                    nullableLong(item.getLocationId()),
                    batchNo,
                    quantity,
                    item.getUnitPrice(),
                    "PURCHASE_IN",
                    receiptNo,
                    receiptId,
                    "IQC",
                    item.getId(),
                    receiptNo,
                    user.userId,
                    "采购到货过账，待 IQC 放行");
            mapper.addReceivedQuantity(
                    item.getOrderItemId(), quantity);
        }
        mapper.postReceipt(receiptId);
        Long orderId = receipt.getOrderId();
        Integer outstanding = mapper.outstandingReceiptItemCount(orderId);
        mapper.updateOrderStatus(
                orderId, outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED");
        return required(mapper.receiptById(receiptId), "采购到货单不存在");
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

    private String searchPattern(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return null;
        }
        return "%" + keyword.trim() + "%";
    }

    private <T> T required(T row, String message) {
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, message);
        }
        return row;
    }

    private Long nullableLong(Long value) {
        return value == null || value == 0 ? null : value;
    }

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
