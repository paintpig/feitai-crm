package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseBalanceOption {

    private Long id;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String unitCode;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationName;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal availableQuantity;
    private String qualityStatus;
}
