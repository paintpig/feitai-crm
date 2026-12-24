package com.feitai.crm.model.inventory;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryLogView {

    private Long id;
    private String bizType;
    private String bizNo;
    private Long bizId;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String unitCode;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private String batchNo;
    private BigDecimal quantityChange;
    private BigDecimal balanceAfter;
    private BigDecimal unitCost;
    private String remark;
    private String operatorName;
    private Timestamp createdAt;
}
