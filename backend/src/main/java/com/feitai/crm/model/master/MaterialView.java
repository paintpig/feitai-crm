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
    private String brand;
    private String seriesCode;
    private String productSeries;
    private String capacitanceCode;
    private BigDecimal nominalCapacitance;
    private String capacitanceTolerance;
    private String toleranceCode;
    private String voltageCode;
    private BigDecimal ratedVoltage;
    private BigDecimal diameterMm;
    private BigDecimal heightMm;
    private String caseSizeCode;
    private String leadType;
    private BigDecimal cpWireDiameterMm;
    private String formingMethod;
    private String formingSize;
    private String sealMaterial;
    private String coverMaterial;
    private String sleeveMaterial;
    private String sleeveColor;
    private String printColor;
    private String brandCode;
    private String specialCode;
    private BigDecimal testFrequencyHz;
    private String packageSpec;
    private Long categoryId;
    private String categoryName;
    private String categoryPath;
    private String materialType;
    private String unitCode;
    private BigDecimal standardCost;
    private BigDecimal salePrice;
    private BigDecimal safetyStock;
    private Integer status;
    private String remark;

    private String partNo;
    private String partName;
    private String matFlag;
    private Integer materialKind;
    private String catCode;
    private Long subId;
    private String thirdCode;
    private String specText;
    private Long unitId;
    private BigDecimal safeStock;
    private String parseJson;
    private String extJson;
    private String supplierCode;
    private Integer isBomUse;
    private Integer isDanger;
    private Integer isValuable;
    private Integer isValid;
    private String createdBy;
    private java.time.LocalDateTime createdAt;
    private String updatedBy;
    private java.time.LocalDateTime updatedAt;
    private Integer isDeleted;
}
