package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IssueStockRow {

    private Long materialId;
    private Long warehouseId;
    private Long locationId;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal unitCost;
}
