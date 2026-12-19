package com.feitai.crm.model.production;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionWorkOrderLock {

    private Long id;
    private Long productId;
    private BigDecimal plannedQuantity;
    private BigDecimal completedQuantity;
    private Long warehouseId;
    private String status;
}
