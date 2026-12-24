package com.feitai.crm.model.production;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductionFinishedLot {

    private Long finishId;
    private String finishNo;
    private String productionBatchNo;
    private String finishedBatchNo;
    private Date finishDate;
    private BigDecimal quantity;
    private Long warehouseId;
    private Long locationId;
    private String locationCode;
}
