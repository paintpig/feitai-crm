package com.feitai.crm.model.quality;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityPlan {

    private Long id;
    private String planCode;
    private String planName;
    private Integer versionNo;
    private String stage;
    private String materialCode;
    private String productModel;
    private String supplierCode;
    private String customerCode;
    private String process;
    private String samplePlan;
    private String aqlPlan;
    private String frequency;
    private String status;
    private Integer current;
    private Date effectiveFrom;
    private Date effectiveTo;
    private String remark;
    private List<QualityPlanItem> items = new ArrayList<>();
}
