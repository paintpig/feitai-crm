package com.feitai.crm.model.production;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BomSnapshotSource {

    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal lossRate;
    private BigDecimal baseOutputQuantity;
    private BigDecimal standardCost;
}
