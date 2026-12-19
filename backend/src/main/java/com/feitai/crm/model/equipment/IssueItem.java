package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IssueItem {

    private Long id;
    private Long sparePartId;
    private Long warehouseId;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private Long materialId;
}
