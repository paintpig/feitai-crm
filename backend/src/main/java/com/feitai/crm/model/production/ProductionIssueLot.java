package com.feitai.crm.model.production;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductionIssueLot {

    private Long id;
    private Long issueItemId;
    private String issueNo;
    private String materialCode;
    private String materialName;
    private Long stockId;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private Timestamp createdAt;
}
