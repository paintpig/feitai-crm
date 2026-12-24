package com.feitai.crm.model.quality;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualitySample {

    private Long id;
    private Long inspectionItemId;
    private Integer sampleNo;
    private String measuredValue;
    private BigDecimal numericValue;
    private String autoResult;
    private String manualResult;
    private String defectCode;
    private BigDecimal defectQty;
    private String unit;
    private Timestamp measuredAt;
    private String remark;
}
