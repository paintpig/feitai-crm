package com.feitai.crm.model.inventory;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryStockRow {

    private Long id;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal unitCost;
    private Long locationId;
    private String batchNo;
    private String qualityStatus;
    private String qualityReferenceType;
    private Long qualityReferenceId;
}
