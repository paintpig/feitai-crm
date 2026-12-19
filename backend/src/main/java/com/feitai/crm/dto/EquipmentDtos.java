package com.feitai.crm.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public final class EquipmentDtos {

    private EquipmentDtos() {
    }

    public static class DeviceRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String equipmentCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String equipmentName;

        public Long workshopId;
        public Long lineId;
        @Size(max = 64)
        public String equipmentType;

        @Size(max = 128)
        public String specification;

        @Size(max = 128)
        public String manufacturer;
        public String purchaseDate;

        @DecimalMin(value = "1")
        public Integer maintenanceCycleDays = 30;

        @Size(max = 64)
        public String managerName;

        @Min(value = 0)
        @Max(value = 4)
        public Integer status = 1;

        @Size(max = 500)
        public String remark;
    }

    public static class CheckItemRequest {
        @NotNull(message = "请选择点检项目")
        public Long templateId;

        @NotBlank(message = "请选择点检结果")
        @Pattern(regexp = "OK|NG", message = "点检结果只能是 OK 或 NG")
        public String result;

        @Size(max = 500)
        public String abnormalDescription;
    }

    public static class CheckRequest {
        @NotNull(message = "请选择设备")
        public Long equipmentId;

        @NotBlank(message = "请选择点检日期")
        public String checkDate;

        @Size(max = 64)
        public String checker;

        public Boolean autoCreateOrder = Boolean.TRUE;

        @Size(max = 500)
        public String remark;

        @Valid
        @NotEmpty(message = "至少填写一个点检项目")
        public List<CheckItemRequest> items = new ArrayList<>();
    }

    public static class DowntimeRequest {
        @NotNull(message = "请选择设备")
        public Long equipmentId;

        public Long lineId;
        public Long shiftId;

        @NotBlank(message = "请选择停机类型")
        @Pattern(
                regexp = "FAULT|MAINTENANCE|CHANGEOVER|WAITING_MATERIAL|OTHER",
                message = "停机类型不正确")
        public String downtimeType = "FAULT";

        public String startedAt;
        @Size(max = 500)
        public String reason;

        @Size(max = 64)
        public String handler;
    }

    public static class MaintenanceRequest {
        @NotNull(message = "请选择设备")
        public Long equipmentId;

        public Long downtimeId;

        @NotBlank(message = "请选择维保类型")
        @Pattern(
                regexp = "PERIODIC|FAULT|INSPECTION|OVERHAUL",
                message = "维保类型不正确")
        public String maintenanceType = "PERIODIC";

        public String planStartTime;
        public String planEndTime;
        @Size(max = 500)
        public String content;

        @Size(max = 64)
        public String maintainer;

        @Size(max = 500)
        public String remark;
    }

    public static class MaintenanceCompleteRequest {
        @Size(max = 64)
        public String checker;

        @NotBlank(message = "请选择验收结果")
        @Pattern(regexp = "PASS|FAIL", message = "验收结果只能是 PASS 或 FAIL")
        public String result = "PASS";

        @DecimalMin(value = "0")
        public BigDecimal costAmount = BigDecimal.ZERO;

        @Size(max = 500)
        public String content;

        @Size(max = 500)
        public String remark;
    }

    public static class SparePartRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String partCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String partName;

        @NotBlank(message = "不能为空")
        @Pattern(
                regexp = "MECHANICAL|ELECTRICAL|WEAR|CONSUMABLE|TOOLING",
                message = "备件类型不正确")
        public String spareType = "MECHANICAL";

        @Size(max = 64)
        public String equipmentType;

        @Size(max = 128)
        public String specification;

        @Size(max = 16)
        public String unitCode = "PCS";

        @Size(max = 64)
        public String brand;

        public Long supplierId;

        @DecimalMin(value = "0")
        public BigDecimal safetyStock = BigDecimal.ZERO;

        @DecimalMin(value = "0")
        public BigDecimal referencePrice = BigDecimal.ZERO;

        @Min(value = 0)
        @Max(value = 1)
        public Integer status = 1;

        @Size(max = 500)
        public String remark;
    }

    public static class SpareInboundItemRequest {
        @NotNull(message = "请选择备件")
        public Long sparePartId;

        @NotNull(message = "请选择仓库")
        public Long warehouseId;

        public Long locationId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "入库数量必须大于 0")
        public BigDecimal quantity;

        @DecimalMin(value = "0")
        public BigDecimal unitCost = BigDecimal.ZERO;

        @Size(max = 255)
        public String remark;
    }

    public static class SpareInboundRequest {
        public String inboundDate;
        @Pattern(
                regexp = "PURCHASE|RETURN|CHECK_IN|MANUAL",
                message = "入库来源类型不正确")
        public String sourceType = "PURCHASE";

        public Long supplierId;

        @Size(max = 64)
        public String sourceNo;

        @Size(max = 500)
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条入库明细")
        public List<SpareInboundItemRequest> items = new ArrayList<>();
    }

    public static class SpareIssueItemRequest {
        @NotNull(message = "请选择备件")
        public Long sparePartId;

        @NotNull(message = "请选择仓库")
        public Long warehouseId;

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.0001", message = "领用数量必须大于 0")
        public BigDecimal quantity;

        @Size(max = 255)
        public String remark;
    }

    public static class SpareIssueRequest {
        @NotNull(message = "请选择设备")
        public Long equipmentId;

        public Long maintenanceId;
        public Long departmentId;
        public String issueDate;
        @Size(max = 64)
        public String requester;

        @Size(max = 500)
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一条领用明细")
        public List<SpareIssueItemRequest> items = new ArrayList<>();
    }
}
