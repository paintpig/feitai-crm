package com.feitai.crm.model.inventory;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryStockView {

    private Long id;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String specification;
    private String unitCode;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private String locationName;
    private String batchNo;
    private Date expireDate;
    private Timestamp receivedAt;
    private BigDecimal quantity;
    private BigDecimal lockedQuantity;
    private BigDecimal availableQuantity;
    private BigDecimal unitCost;
    private BigDecimal stockAmount;
    private BigDecimal safetyStock;
    private Integer belowSafety;
    private String qualityStatus;
    private String qualityReferenceType;
    private Long qualityReferenceId;
    private Timestamp updatedAt;
}
