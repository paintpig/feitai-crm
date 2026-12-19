package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseCheckItem {

    private Long id;
    private Long stockId;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long warehouseId;

    private Integer lineNo;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String unitCode;
    private String specification;
    private Long locationId;
    private String locationName;
    private String batchNo;
    private BigDecimal bookQuantity;
    private BigDecimal actualQuantity;
    private BigDecimal differenceQuantity;
    private String resultType;
    private String remark;
}
