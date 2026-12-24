package com.feitai.crm.service;

import java.math.BigDecimal;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.SalesMapper;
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
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesService {

    private final SalesMapper mapper;
    private final InventoryService inventoryService;
    private final QualityService qualityService;

    public SalesService(
            SalesMapper mapper,
            InventoryService inventoryService,
            QualityService qualityService) {
        this.mapper = mapper;
        this.inventoryService = inventoryService;
        this.qualityService = qualityService;
    }

    public PageResult<SalesOrderView> orders(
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

    public PageResult<SalesDeliveryView> deliveries(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = mapper.countDeliveries(search);
        return new PageResult<>(
                mapper.deliveries(search, pageSize, PageParams.offset(page, pageSize)),
                total,
                page,
                pageSize);
    }

    public PageResult<SalesReturnView> returns(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = mapper.countReturns(search);
        return new PageResult<>(
                mapper.returns(search, pageSize, PageParams.offset(page, pageSize)),
                total,
                page,
                pageSize);
    }

    public List<SalesOrderReference> orderReferences(String keyword) {
        return mapper.orderReferences(searchPattern(keyword));
    }

    public List<SalesDeliveryReference> deliveryReferences(String keyword) {
        return mapper.deliveryReferences(searchPattern(keyword));
    }

    public SalesSummary summary() {
        return mapper.summary();
    }

    @Transactional
    public SalesOrderView createOrder(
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
        return required(mapper.orderById(id), "销售订单保存失败");
    }

    @Transactional
    public SalesDeliveryView createDelivery(
            ErpDtos.DeliveryRequest request,
            CurrentUser user) {
        SalesOrderForDelivery order = required(
                mapper.orderForDelivery(request.orderId), "销售订单不存在");
        if ("CANCELLED".equals(order.getStatus()) || "CLOSED".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "已关闭或作废的销售订单不能出库");
        }
        requireWarehouse(request.warehouseId);
        List<SalesOutstandingItem> items = mapper.outstandingDeliveryItems(request.orderId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "销售订单已全部出库");
        }
        String documentNo = ErpSupport.documentNo("SD");
        mapper.insertDelivery(
                documentNo,
                request.orderId,
                order.getCustomerId(),
                ErpSupport.dateOrToday(request.deliveryDate),
                request.warehouseId,
                request.remark,
                user.userId);
        Long id = idOf(mapper.findDeliveryIdByNo(documentNo));
        for (SalesOutstandingItem item : items) {
            mapper.insertDeliveryItem(
                    id,
                    item.getId(),
                    item.getMaterialId(),
                    item.getQuantity(),
                    item.getUnitPrice());
        }
        return required(mapper.deliveryById(id), "销售出库单保存失败");
    }

    @Transactional
    public SalesDeliveryView postDelivery(Long deliveryId, CurrentUser user) {
        SalesDeliveryLock delivery = required(
                mapper.lockedDelivery(deliveryId), "销售出库单不存在");
        if (!"DRAFT".equals(delivery.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿出库单可以过账");
        }
        qualityService.requireDeliveryReleased(deliveryId);
        List<SalesDeliveryItem> items = mapper.deliveryItems(deliveryId);
        Long warehouseId = delivery.getWarehouseId();
        String deliveryNo = delivery.getDeliveryNo();
        for (SalesDeliveryItem item : items) {
            BigDecimal quantity = item.getQuantity();
            Long materialId = item.getMaterialId();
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
                    item.getOrderItemId(), quantity);
        }
        mapper.postDelivery(deliveryId);
        Long orderId = delivery.getOrderId();
        Integer outstanding = mapper.outstandingDeliveryItemCount(orderId);
        mapper.updateOrderStatus(
                orderId, outstanding == null || outstanding == 0 ? "CLOSED" : "APPROVED");
        return required(mapper.deliveryById(deliveryId), "销售出库单不存在");
    }

    @Transactional
    public SalesReturnView createReturn(
            ErpDtos.SalesReturnRequest request,
            CurrentUser user) {
        SalesDeliveryForReturn delivery = required(
                mapper.deliveryForReturn(request.deliveryId), "销售出库单不存在");
        if (!"POSTED".equals(delivery.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有已过账出库单可以退货");
        }
        requireWarehouse(request.warehouseId);
        List<SalesReturnOutstandingItem> items = mapper.outstandingReturnItems(request.deliveryId);
        if (items.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "该出库单已全部退货");
        }
        String documentNo = ErpSupport.documentNo("SR");
        mapper.insertReturn(
                documentNo,
                request.deliveryId,
                delivery.getCustomerId(),
                ErpSupport.dateOrToday(request.returnDate),
                request.warehouseId,
                request.reason,
                user.userId);
        Long id = idOf(mapper.findReturnIdByNo(documentNo));
        for (SalesReturnOutstandingItem item : items) {
            mapper.insertReturnItem(
                    id,
                    item.getId(),
                    item.getMaterialId(),
                    item.getQuantity(),
                    item.getUnitPrice());
        }
        return required(mapper.returnById(id), "销售退货单保存失败");
    }

    @Transactional
    public SalesReturnView postReturn(Long returnId, CurrentUser user) {
        SalesReturnLock returnOrder = required(
                mapper.lockedReturn(returnId), "销售退货单不存在");
        if (!"DRAFT".equals(returnOrder.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "只有草稿退货单可以过账");
        }
        List<SalesReturnItem> items = mapper.returnItems(returnId);
        Long warehouseId = returnOrder.getWarehouseId();
        String returnNo = returnOrder.getReturnNo();
        for (SalesReturnItem item : items) {
            BigDecimal quantity = item.getQuantity();
            Long materialId = item.getMaterialId();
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
                    item.getDeliveryItemId(), quantity);
        }
        mapper.postReturn(returnId);
        return required(mapper.returnById(returnId), "销售退货单不存在");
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

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "单据保存失败");
        }
        return id;
    }
}
