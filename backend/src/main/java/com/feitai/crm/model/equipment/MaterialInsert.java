package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaterialInsert {

    private Long id;
    private String materialCode;
    private String materialName;
    private String specification;
    private Long categoryId;
    private String unitCode;
    private BigDecimal referencePrice;
    private BigDecimal safetyStock;
    private Integer status;
    private String remark;
}
