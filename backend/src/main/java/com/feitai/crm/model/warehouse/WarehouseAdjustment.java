package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;
import java.sql.Date;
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
public class WarehouseAdjustment {

    private Long id;
    private String adjustNo;
    private Date adjustDate;
    private Long sourceCheckId;
    private String sourceCheckNo;
    private String status;
    private BigDecimal totalQuantity;
    private String remark;
    private Timestamp createdAt;
    private Timestamp postedAt;
    private Long itemCount;

    @JsonIgnore
    private Long createdBy;
}
