package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpareInventoryLine {

    private Long id;
    private Long sparePartId;
    private String partCode;
    private String partName;
    private String unitCode;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal availableQuantity;
    private BigDecimal unitCost;
    private BigDecimal stockAmount;
    private BigDecimal safetyStock;
    private Integer lowStock;
    private Timestamp receivedAt;
}
