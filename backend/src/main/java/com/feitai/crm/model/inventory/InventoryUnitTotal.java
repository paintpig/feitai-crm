package com.feitai.crm.model.inventory;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryUnitTotal {

    private String unitCode;
    private BigDecimal quantity;
}
