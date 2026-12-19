package com.feitai.crm.model.production;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionMaterial {

    private Long id;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String unitCode;
    private BigDecimal requiredQuantity;
    private BigDecimal issuedQuantity;
    private BigDecimal remainingQuantity;
    private BigDecimal unitCost;
}
