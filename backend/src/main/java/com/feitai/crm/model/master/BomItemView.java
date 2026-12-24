package com.feitai.crm.model.master;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BomItemView {

    private Long id;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String materialSpecification;
    private String unitCode;
    private String itemRole;
    private String substituteGroup;
    private Boolean primaryFlag;
    private String materialSpecConstraint;
    private String processParams;
    private BigDecimal quantity;
    private BigDecimal lossRate;
    private Integer sortNo;
    private String remark;
}
