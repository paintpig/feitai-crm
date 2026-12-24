package com.feitai.crm.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public final class ErpDtos {

    private ErpDtos() {
    }

    public static class MaterialRequest {
        @Size(max = 64)
        public String materialCode;

        @Size(max = 100)
        public String materialName;

        public String specification;
        public String brand;
        public String seriesCode;
        public String productSeries;
        public String capacitanceCode;

        @DecimalMin(value = "0")
        public BigDecimal nominalCapacitance;

        public String capacitanceTolerance;
        public String toleranceCode;
        public String voltageCode;

        @DecimalMin(value = "0")
        public BigDecimal ratedVoltage;

        @DecimalMin(value = "0")
        public BigDecimal diameterMm;

        @DecimalMin(value = "0")
        public BigDecimal heightMm;

        public String caseSizeCode;
        public String leadType;

        @DecimalMin(value = "0")
        public BigDecimal cpWireDiameterMm;

        public String formingMethod;
        public String formingSize;
        public String sealMaterial;
        public String coverMaterial;
        public String sleeveMaterial;
        public String sleeveColor;
        public String printColor;
        public String brandCode;
        public String specialCode;

        @DecimalMin(value = "0")
        public BigDecimal testFrequencyHz;

        public String packageSpec;

        @NotNull(message = "请选择物料分类")
        public Long categoryId;

        @Pattern(regexp = "FINISHED|SEMI_FINISHED|RAW|AUXILIARY", message = "物料类型不正确")
        public String materialType = "RAW";

        @Size(max = 32)
        public String unitCode;

        @DecimalMin(value = "0")
        public BigDecimal standardCost;

        @DecimalMin(value = "0")
        public BigDecimal salePrice;

        @DecimalMin(value = "0")
        public BigDecimal safetyStock;

        public Integer status = 1;
        public String remark;

        @Size(max = 64)
        public String partNo;

        @Size(max = 100)
        public String partName;

        @Size(max = 1)
        public String matFlag;

        @Min(value = 1, message = "物料种类不正确")
        @javax.validation.constraints.Max(value = 3, message = "物料种类不正确")
        public Integer materialKind;

        @Size(max = 4)
        public String catCode;

        public Long subId;

        @Size(max = 10)
        public String thirdCode;

        @Size(max = 120)
        public String specText;

        public Long unitId;

        @DecimalMin(value = "0")
        public BigDecimal safeStock;

        public String parseJson;
        public String extJson;
        public Map<String, String> ruleInputs;
        public String resolvedRuleCode;
        public String resolvedRuleVersion;

        @Size(max = 20)
        public String supplierCode;

        public Integer isBomUse;
        public Integer isDanger;
        public Integer isValuable;
        public Integer isValid;
    }

    public static class MaterialCodePreviewRequest {
        @NotNull(message = "请选择物料分类")
        public Long categoryId;

        public Map<String, String> ruleInputs;
    }

    public static class MaterialCategoryRequest {
        public Long parentId = 0L;

        @NotBlank(message = "不能为空")
        @Size(max = 10)
        public String categoryCode;

        @NotBlank(message = "不能为空")
        @Size(max = 60)
        public String categoryName;

        @Size(max = 10)
        public String defaultWarehouseZone;

        @Size(max = 2)
        public String matFlag;

        @Min(value = 0, message = "排序号不能小于 0")
        public Integer sortNo = 0;

        public Integer status = 1;

        @Size(max = 200)
        public String remark;
    }

    public static class CustomerMaterialRequest {
        @NotNull(message = "请选择客户")
        public Long customerId;

        @NotNull(message = "请选择内部产品")
        public Long materialId;

        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String customerPartNo;

        @Size(max = 128)
        public String customerProductName;

        @Size(max = 255)
        public String customerSpec;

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

        @Pattern(regexp = "^[A-Za-z0-9]{2}$", message = "料号供货商别必须为 2 位字母或数字")
        public String materialCode;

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

        @Size(max = 16)
        public String zoneCode;

        @Size(max = 32)
        public String zoneType = "GENERAL";

        @Size(max = 128)
        public String storageMethod;

        @Size(max = 500)
        public String allowedMaterials;

        public BigDecimal temperatureMin;
        public BigDecimal temperatureMax;
        public BigDecimal humidityMin;
        public BigDecimal humidityMax;

        @Size(max = 20)
        public String controlLevel = "NORMAL";

        public Boolean dualLockFlag = Boolean.FALSE;
        public Boolean isolationFlag = Boolean.FALSE;

        @Size(max = 20)
        public String inventoryCycle = "MONTHLY";

        @Size(max = 20)
        public String fifoPolicy = "FIFO";

        public Boolean dailyLedgerFlag = Boolean.FALSE;

        @Size(max = 500)
        public String managementRequirement;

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

        @Size(max = 16)
        public String zoneCode;

        @Size(max = 16)
        public String aisleNo;

        @Size(max = 16)
        public String rackNo;

        @Size(max = 16)
        public String levelNo;

        @Size(max = 16)
        public String binNo;

        public BigDecimal temperatureMin;
        public BigDecimal temperatureMax;
        public BigDecimal humidityMin;
        public BigDecimal humidityMax;

        @Size(max = 20)
        public String controlLevel = "NORMAL";

        public Boolean hazardousFlag = Boolean.FALSE;
        public Boolean isolationFlag = Boolean.FALSE;
        public Boolean lockRequiredFlag = Boolean.FALSE;

        @DecimalMin(value = "0")
        public BigDecimal capacityQuantity;

        @Size(max = 20)
        public String inventoryCycle;

        public Integer status = 1;
    }

    public static class BomItemRequest {
        @NotNull(message = "不能为空")
        public Long materialId;

        @Size(max = 32)
        public String itemRole = "COMPONENT";

        @Size(max = 64)
        public String substituteGroup;

        public Boolean primaryFlag = Boolean.TRUE;

        @Size(max = 255)
        public String materialSpecConstraint;

        @Size(max = 500)
        public String processParams;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001")
        public BigDecimal quantity;

        @DecimalMin(value = "0")
        public BigDecimal lossRate = BigDecimal.ZERO;

        public Integer sortNo = 0;
        public String remark;
    }

    public static class BomRequest {
        @NotBlank(message = "不能为空")
        public String bomCode;

        @NotNull(message = "不能为空")
        public Long productId;

        public String versionNo = "V1.0";
        public String status = "ACTIVE";
        public String effectiveDate;

        @DecimalMin(value = "0.0001")
        public BigDecimal baseOutputQuantity = BigDecimal.ONE;

        @Size(max = 500)
        public String processSpec;

        @Size(max = 1000)
        public String specialRequirement;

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

    public static class WarehouseQualityDispositionRequest {
        @NotBlank(message = "请选择隔离品处置方式")
        public String action;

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
