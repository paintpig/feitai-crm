package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseStockRow {

    private Long id;
    private Long materialId;
    private Long warehouseId;
    private Long locationId;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal unitCost;
    private String qualityStatus;
    private String qualityReferenceType;
    private Long qualityReferenceId;
}
