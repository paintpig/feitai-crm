package com.feitai.crm.model.quality;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityInspectionItem {

    private Long id;
    private String itemCode;
    private String itemName;
    private String standardReq;
    private String methodTool;
    private String measuredValue;
    private String judgeLevel;
    private String judgeResult;
    private String defectCode;
    private BigDecimal defectQty;
    private String disposal;
    private String remark;
}
