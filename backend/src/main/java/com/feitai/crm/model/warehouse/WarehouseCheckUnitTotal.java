package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseCheckUnitTotal {

    @JsonIgnore
    private Long checkId;
    private String unitCode;
    private BigDecimal actualQuantity;
    private BigDecimal differenceQuantity;
}
