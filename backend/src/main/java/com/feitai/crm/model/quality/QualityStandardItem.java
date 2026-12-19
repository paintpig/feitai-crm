package com.feitai.crm.model.quality;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityStandardItem {

    private Long id;
    private String itemCode;
    private String stage;
    private String process;
    private String itemName;
    private String methodTool;
    private String standardReq;
    private String aqlPlan;
    private String frequency;
    private String judgeLevel;
    private Integer sortNo;
    private Integer status;
    private String remark;
}
