package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SparePartOption {

    private Long id;
    private String partCode;
    private String partName;
    private String equipmentType;
    private Integer status;
    private BigDecimal referencePrice;
    private BigDecimal totalStock;
}
