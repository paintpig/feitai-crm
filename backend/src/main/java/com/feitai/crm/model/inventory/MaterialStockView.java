package com.feitai.crm.model.inventory;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaterialStockView {

    private Long warehouseId;
    private String warehouseName;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal availableQuantity;
    private Long locationId;
    private String batchNo;
    private String qualityStatus;
    private Timestamp receivedAt;
}
