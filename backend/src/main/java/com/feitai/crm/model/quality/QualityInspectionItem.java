package com.feitai.crm.model.quality;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityInspectionItem {

    private Long id;
    private String itemCode;
    private Long planItemId;
    private String itemName;
    private String standardReq;
    private String methodTool;
    private String valueType;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String targetValue;
    private String unit;
    private Integer sampleCount;
    private Long sampleCountSaved;
    private String measuredValue;
    private String judgeLevel;
    private String judgeResult;
    private String defectCode;
    private BigDecimal defectQty;
    private String disposal;
    private String remark;
    private List<QualitySample> samples = new ArrayList<>();
}
