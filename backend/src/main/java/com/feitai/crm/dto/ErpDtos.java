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

    public static class WarehouseLocationRequest {
        @NotNull(message = "请选择仓库")
        public Long warehouseId;

        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String locationCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String locationName;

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

    public static class WarehouseFreezeRequest {
        @NotNull(message = "请选择库存余额")
        public Long stockId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "冻结数量必须大于 0")
        public BigDecimal quantity;

        @NotBlank(message = "请选择冻结类型")
        public String freezeType;

        public String sourceNo;
        public String remark;
    }

    public static class WarehouseUnfreezeRequest {
        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "解冻数量必须大于 0")
        public BigDecimal quantity;

        public String remark;
    }

    public static class WarehouseTransferItemRequest {
        @NotNull(message = "请选择物料")
        public Long materialId;

        public Long fromLocationId;
        public Long toLocationId;
        public String batchNo;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "调拨数量必须大于 0")
        public BigDecimal quantity;

        public String remark;
    }

    public static class WarehouseTransferRequest {
        public String transferDate;

        @NotNull(message = "请选择调出仓库")
        public Long fromWarehouseId;

        @NotNull(message = "请选择调入仓库")
        public Long toWarehouseId;

        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条调拨明细")
        public List<WarehouseTransferItemRequest> items = new ArrayList<>();
    }

    public static class WarehouseTransferReverseRequest {
        public String reason;
    }

    public static class WarehouseCheckRequest {
        public String checkDate;

        @NotNull(message = "请选择盘点仓库")
        public Long warehouseId;

        public Long locationId;
        public String remark;
    }

    public static class WarehouseCheckItemRequest {
        @NotNull(message = "不能为空")
        public Long id;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0", message = "实盘数量不能小于 0")
        public BigDecimal actualQuantity;

        public String remark;
    }

    public static class WarehouseCheckSaveRequest {
        public Boolean submit = Boolean.FALSE;

        @Valid
        @NotEmpty(message = "盘点明细不能为空")
        public List<WarehouseCheckItemRequest> items = new ArrayList<>();
    }

    public static class WarehouseOtherIoItemRequest {
        @NotNull(message = "请选择物料")
        public Long materialId;

        @NotNull(message = "请选择仓库")
        public Long warehouseId;

        public Long locationId;
        public String batchNo;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "数量必须大于 0")
        public BigDecimal quantity;

        @DecimalMin(value = "0", message = "单位成本不能小于 0")
        public BigDecimal unitCost = BigDecimal.ZERO;

        public String remark;
    }

    public static class WarehouseOtherIoRequest {
        @NotBlank(message = "请选择出入库类型")
        public String ioType;

        public String businessDate;
        public String sourceNo;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条出入库明细")
        public List<WarehouseOtherIoItemRequest> items = new ArrayList<>();
    }

    public static class WarehouseAdjustItemRequest {
        @NotNull(message = "请选择物料")
        public Long materialId;

        @NotNull(message = "请选择仓库")
        public Long warehouseId;

        public Long locationId;
        public String batchNo;

        @NotNull(message = "不能为空")
        public BigDecimal quantity;

        @DecimalMin(value = "0", message = "单位成本不能小于 0")
        public BigDecimal unitCost = BigDecimal.ZERO;

        public String remark;
    }

    public static class WarehouseAdjustRequest {
        public String adjustDate;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条调整明细")
        public List<WarehouseAdjustItemRequest> items = new ArrayList<>();
    }
}
