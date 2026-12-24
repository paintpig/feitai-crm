package com.feitai.crm.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public final class QualityDtos {

    private QualityDtos() {
    }

    public static class InspectionCreateRequest {
        @NotNull(message = "请选择来源单据")
        public Long sourceOptionId;

        public Long planId;
        public String inspectionDate;
        public String process;
        public String shift;
        public String machineNo;

        @DecimalMin(value = "0", message = "批量不能小于 0")
        public BigDecimal batchQty;

        @DecimalMin(value = "0", message = "抽样数量不能小于 0")
        public BigDecimal sampleQty;

        public String brand;
        public String caseSpec;
        public String inspectorCode;
        public String reviewerCode;
        public String releaseCode;
        public String remark;
    }

    public static class PlanSaveRequest {
        @NotBlank(message = "方案编码不能为空")
        @Size(max = 64)
        public String planCode;

        @NotBlank(message = "方案名称不能为空")
        @Size(max = 128)
        public String planName;

        @NotBlank(message = "请选择检验环节")
        @Pattern(regexp = "IQC|IPQC|FQC|OQC", message = "检验环节不正确")
        public String stage;

        public String materialCode;
        public String productModel;
        public String supplierCode;
        public String customerCode;
        public String process;
        public String samplePlan;
        public String aqlPlan;
        public String frequency;
        public String effectiveFrom;
        public String effectiveTo;
        public String remark;

        @NotEmpty(message = "检验方案至少需要一个检验项目")
        public List<PlanItemRequest> items = new ArrayList<>();
    }

    public static class PlanItemRequest {
        @NotBlank(message = "项目编码不能为空")
        @Size(max = 32)
        public String itemCode;

        @NotBlank(message = "检验项目不能为空")
        @Size(max = 100)
        public String itemName;

        public String methodTool;
        public String standardReq;

        @NotBlank(message = "请选择取值类型")
        @Pattern(regexp = "TEXT|NUMERIC|BOOLEAN", message = "取值类型不正确")
        public String valueType = "TEXT";

        public BigDecimal lowerLimit;
        public BigDecimal upperLimit;
        public String targetValue;
        public String unit;

        @Min(value = 0, message = "样品数量不能小于 0")
        public Integer sampleCount = 0;

        @NotBlank(message = "请选择判定级别")
        public String judgeLevel = "主要项";

        public String aqlPlan;
        public String frequency;
        public Integer sortNo = 0;
        public Integer status = 1;
        public String remark;
    }

    public static class SampleRequest {
        @NotNull(message = "样品序号不能为空")
        @Min(value = 1, message = "样品序号必须大于 0")
        public Integer sampleNo;

        @Size(max = 200)
        public String measuredValue;

        public BigDecimal numericValue;

        @Pattern(regexp = "OK|NG", message = "手工判定仅支持 OK 或 NG")
        public String manualResult;

        public String defectCode;

        @DecimalMin(value = "0", message = "不良数量不能小于 0")
        public BigDecimal defectQty;

        public String remark;
    }

    public static class JudgeRequest {
        @Size(max = 200)
        public String measuredValue;

        public String defectCode;

        @DecimalMin(value = "0", message = "不良数量不能小于 0")
        public BigDecimal defectQty = BigDecimal.ZERO;

        public String disposal;
        public Integer dutyType;
        public String dutyName;
        public String remark;
    }

    public static class DecisionRequest {
        @NotBlank(message = "请选择处理动作")
        public String action;

        public String remark;
    }

    public static class DefectDispositionRequest {
        @NotBlank(message = "请选择台账状态")
        public String recordStatus;

        public Integer dutyType;
        public String dutyName;
        public String handlerCode;
        public String disposalCode;
        public String remark;
    }

    public static class StandardItemRequest {
        @NotBlank(message = "项目编码不能为空")
        @Size(max = 32)
        public String itemCode;

        @NotBlank(message = "请选择检验环节")
        @Pattern(regexp = "IQC|IPQC|FQC|OQC", message = "检验环节不正确")
        public String stage;

        @NotBlank(message = "检验工序不能为空")
        @Size(max = 32)
        public String process;

        @NotBlank(message = "检验项目不能为空")
        @Size(max = 100)
        public String itemName;

        public String methodTool;
        public String standardReq;
        public String aqlPlan;
        public String frequency;

        @NotBlank(message = "请选择判定级别")
        public String judgeLevel = "主要项";

        public Integer sortNo = 0;
        public Integer status = 1;
        public String remark;
    }

    public static class DefectCodeRequest {
        @NotBlank(message = "缺陷代码不能为空")
        @Size(max = 10)
        public String defectCode;

        @NotBlank(message = "缺陷分类不能为空")
        @Size(max = 20)
        public String defectCategory;

        @NotBlank(message = "缺陷描述不能为空")
        @Size(max = 200)
        public String defectDesc;

        public String applyStage;

        @NotBlank(message = "请选择判定级别")
        public String judgeLevel = "主要项";

        public Integer status = 1;
        public String remark;
    }
}
