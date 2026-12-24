package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;
import java.sql.Timestamp;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseFreeze {

    private Long id;
    private String freezeNo;
    private Long stockId;
    private String freezeType;
    private BigDecimal initialQuantity;
    private BigDecimal quantity;
    private String status;
    private String sourceNo;
    private Long sourceLineId;
    private String remark;
    private Timestamp createdAt;
    private Timestamp releasedAt;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationName;
    private String batchNo;
    private BigDecimal stockQuantity;
    private BigDecimal lockedQuantity;
    private BigDecimal availableQuantity;
    private String createdByName;

    @JsonIgnore
    private Long createdBy;
}
