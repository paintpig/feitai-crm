package com.feitai.crm.model.quality;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityInspectionView {

    private Long id;
    private String stage;
    private String inspectionNo;
    private Date inspectionDate;
    private String sourceNo;
    private String partnerName;
    private String materialProduct;
    private String batchNo;
    private BigDecimal batchQty;
    private BigDecimal sampleQty;
    private String inspectorCode;
    private String conclusion;
    private String status;
    private Integer releaseFlag;
    private String planCode;
    private Integer planVersion;
    private Long itemCount;
    private Long judgedCount;
    private Long ngCount;
    private Timestamp createdAt;
}
