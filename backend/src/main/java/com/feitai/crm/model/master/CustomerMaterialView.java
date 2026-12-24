package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerMaterialView {

    private Long id;
    private Long customerId;
    private String customerCode;
    private String customerName;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String materialSpecification;
    private String customerPartNo;
    private String customerProductName;
    private String customerSpec;
    private Integer status;
    private String remark;
}
