package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InboundItem {

    private Long id;
    private Long sparePartId;
    private Long warehouseId;
    private Long locationId;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private Long materialId;
}
