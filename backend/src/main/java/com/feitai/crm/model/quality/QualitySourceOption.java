package com.feitai.crm.model.quality;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualitySourceOption {

    private Long id;
    private Long sourceId;
    private String sourceNo;
    private String parentNo;
    private String sourceStatus;
    private String partnerCode;
    private String partnerName;
    private String itemCode;
    private String itemName;
    private String specification;
    private String batchNo;
    private BigDecimal quantity;
    private Date businessDate;
}
