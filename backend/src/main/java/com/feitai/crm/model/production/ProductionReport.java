package com.feitai.crm.model.production;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionReport {

    private Long id;
    private Long routeItemId;
    private Integer stepNo;
    private String processCode;
    private String processName;
    private Date reportDate;
    private BigDecimal inputQuantity;
    private BigDecimal goodQuantity;
    private BigDecimal defectQuantity;
    private BigDecimal reworkQuantity;
    private BigDecimal scrapQuantity;
    private Long equipmentId;
    private String equipmentName;
    private String workstation;
    private Long shiftId;
    private String shiftName;
    private Timestamp startedAt;
    private Timestamp endedAt;
    private String remark;
}
