package com.feitai.crm.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public final class ProductionDtos {

    private ProductionDtos() {
    }

    public static class WorkOrderRequest {

        @NotNull(message = "不能为空")
        public Long productId;

        public Long bomId;
        public Long routeId;
        public Long sourceOrderId;
        public String productionBatchNo;
        public Long workshopId;
        public Long lineId;
        public Long shiftId;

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

        @DecimalMin(value = "0")
        public BigDecimal inputQuantity;

        @DecimalMin(value = "0")
        public BigDecimal reworkQuantity = BigDecimal.ZERO;

        @DecimalMin(value = "0")
        public BigDecimal scrapQuantity = BigDecimal.ZERO;

        public Long routeItemId;
        public Integer stepNo;
        public String processCode;
        public String processName;
        public Long equipmentId;
        public String workstation;
        public Long shiftId;
        public String startedAt;
        public String endedAt;
        public String batchNo;
        public Long warehouseId;
        public Long locationId;
        public String actionDate;
        public String remark;
    }

    public static class RouteRequest {

        @NotNull(message = "不能为空")
        public Long productId;

        @NotNull(message = "不能为空")
        @Size(max = 64, message = "长度不能超过 64 个字符")
        public String routeCode;

        @NotNull(message = "不能为空")
        @Size(max = 128, message = "长度不能超过 128 个字符")
        public String routeName;

        public String versionNo = "V1.0";
        public String effectiveDate;
        public String expiryDate;
        public Long workshopId;
        public Long lineId;
        public Integer status = 1;
        public String remark;

        @Valid
        @NotEmpty(message = "至少需要一道工序")
        public List<RouteItemRequest> items = new ArrayList<>();
    }

    public static class RouteItemRequest {

        @NotNull(message = "不能为空")
        public Long processId;

        @NotNull(message = "不能为空")
        public Integer stepNo;

        @DecimalMin(value = "0")
        public BigDecimal standardMinutes;
        public Boolean keyStep = false;
        public Boolean qcStep = false;
        public String equipmentType;
        public String standardParameters;
        public String remark;
    }
}
