package com.feitai.crm.model.production;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionReport {

    private Long id;
    private String processName;
    private Date reportDate;
    private BigDecimal goodQuantity;
    private BigDecimal defectQuantity;
    private String remark;
}
