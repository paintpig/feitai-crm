package com.feitai.crm.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public final class ErpDtos {

    private ErpDtos() {
    }

    public static class MaterialRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String materialCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String materialName;

        public String specification;
        public Long categoryId;

        @Pattern(regexp = "FINISHED|SEMI_FINISHED|RAW|AUXILIARY", message = "物料类型不正确")
        public String materialType = "RAW";

        @NotBlank(message = "不能为空")
        public String unitCode = "PCS";

        @DecimalMin(value = "0")
        public BigDecimal standardCost = BigDecimal.ZERO;

        @DecimalMin(value = "0")
        public BigDecimal salePrice = BigDecimal.ZERO;

        @DecimalMin(value = "0")
        public BigDecimal safetyStock = BigDecimal.ZERO;

        public Integer status = 1;
        public String remark;
    }

    public static class SupplierRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String supplierCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String supplierName;

        public String contactName;
        public String mobile;
        public String email;
        public String address;
        public Integer status = 1;
        public String remark;
    }

    public static class CustomerRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String customerCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String customerName;

        public String contactName;
        public String mobile;
        public String email;
        public String address;

        @DecimalMin(value = "0")
        public BigDecimal creditLimit = BigDecimal.ZERO;

        public Integer status = 1;
        public String remark;
    }

    public static class WarehouseRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String warehouseCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String warehouseName;

        public String managerName;
        public String address;
        public Integer status = 1;
    }

    public static class BomItemRequest {
        @NotNull(message = "不能为空")
        public Long materialId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001")
        public BigDecimal quantity;

        @DecimalMin(value = "0")
        public BigDecimal lossRate = BigDecimal.ZERO;

        public Integer sortNo = 0;
    }

    public static class BomRequest {
        @NotBlank(message = "不能为空")
        public String bomCode;

        @NotNull(message = "不能为空")
        public Long productId;

        public String versionNo = "V1.0";
        public String status = "ACTIVE";
        public String effectiveDate;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条BOM明细")
        public List<BomItemRequest> items = new ArrayList<>();
    }

    public static class DocumentItemRequest {
        @NotNull(message = "不能为空")
        public Long materialId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001")
        public BigDecimal quantity;

        @DecimalMin(value = "0")
        public BigDecimal unitPrice = BigDecimal.ZERO;

        public String batchNo;
        public Long locationId;
        public String remark;
    }

    public static class RequisitionRequest {
        public Long applicantId;
        public String requiredDate;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条采购申请明细")
        public List<DocumentItemRequest> items = new ArrayList<>();
    }

    public static class PurchaseOrderRequest {
        @NotNull(message = "不能为空")
        public Long supplierId;

        public String orderDate;
        public String expectedDate;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条采购订单明细")
        public List<DocumentItemRequest> items = new ArrayList<>();
    }

    public static class ReceiptRequest {
        @NotNull(message = "不能为空")
        public Long orderId;

        @NotNull(message = "不能为空")
        public Long warehouseId;

        public String receiptDate;
        public String remark;
    }

    public static class WorkOrderRequest {
        @NotNull(message = "不能为空")
        public Long productId;

        public Long bomId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001")
        public BigDecimal plannedQuantity;

        public String startDate;
        public String dueDate;
        public String priority = "NORMAL";
        public Long warehouseId;
        public String remark;
    }

    public static class ProductionActionRequest {
        @DecimalMin(value = "0")
        public BigDecimal goodQuantity;

        @DecimalMin(value = "0")
        public BigDecimal defectQuantity = BigDecimal.ZERO;

        public String processName;
        public String batchNo;
        public Long warehouseId;
        public Long locationId;
        public String actionDate;
        public String remark;
    }

    public static class SalesOrderRequest {
        @NotNull(message = "不能为空")
        public Long customerId;

        public String orderDate;
        public String deliveryDate;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条销售订单明细")
        public List<DocumentItemRequest> items = new ArrayList<>();
    }

    public static class DeliveryRequest {
        @NotNull(message = "不能为空")
        public Long orderId;

        @NotNull(message = "不能为空")
        public Long warehouseId;

        public String deliveryDate;
        public String remark;
    }

    public static class SalesReturnRequest {
        @NotNull(message = "不能为空")
        public Long deliveryId;

        @NotNull(message = "不能为空")
        public Long warehouseId;

        public String returnDate;
        public String reason;
    }
}
