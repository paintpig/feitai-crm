package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseTransferItem {

    private Long id;
    private Long materialId;
    private String materialCode;
    private Long fromLocationId;
    private Long toLocationId;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal unitCost;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer lineNo;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String remark;
}
