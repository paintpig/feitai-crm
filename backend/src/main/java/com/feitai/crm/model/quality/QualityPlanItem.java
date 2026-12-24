package com.feitai.crm.model.quality;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityPlanItem {

    private Long id;
    private Long planId;
    private String itemCode;
    private String itemName;
    private String methodTool;
    private String standardReq;
    private String valueType;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String targetValue;
    private String unit;
    private Integer sampleCount;
    private String judgeLevel;
    private String aqlPlan;
    private String frequency;
    private Integer sortNo;
    private Integer status;
    private String remark;
}
