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
public class WarehouseTransfer {

    private Long id;
    private String transferNo;
    private Date transferDate;
    private Long fromWarehouseId;
    private String fromWarehouseName;
    private Long toWarehouseId;
    private String toWarehouseName;
    private String status;
    private BigDecimal totalQuantity;
    private String remark;
    private Timestamp createdAt;
    private Timestamp postedAt;
    private Timestamp reversedAt;
    private String reversalReason;
    private Long itemCount;

    @JsonIgnore
    private Long createdBy;
}
