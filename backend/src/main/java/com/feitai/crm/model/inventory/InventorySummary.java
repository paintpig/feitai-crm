package com.feitai.crm.model.inventory;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventorySummary {

    private BigDecimal totalQuantity;
    private BigDecimal totalValue;
    private Long warehouseCount;
    private Long batchCount;
}
