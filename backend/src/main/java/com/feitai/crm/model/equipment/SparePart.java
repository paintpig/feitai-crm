package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SparePart {

    private Long id;
    private String partCode;
    private String partName;
    private Long materialId;
    private String materialCode;
    private String unitCode;
    private String specification;
    private BigDecimal safetyStock;
    private BigDecimal referencePrice;
    private String spareType;
    private String equipmentType;
    private String brand;
    private Long supplierId;
    private String supplierName;
    private Integer status;
    private String remark;
    private BigDecimal totalStock;
    private Integer lowStock;
}
