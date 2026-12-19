package com.feitai.crm.model.master;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaterialView {

    private Long id;
    private String materialCode;
    private String materialName;
    private String specification;
    private Long categoryId;
    private String categoryName;
    private String materialType;
    private String unitCode;
    private BigDecimal standardCost;
    private BigDecimal salePrice;
    private BigDecimal safetyStock;
    private Integer status;
    private String remark;
}
