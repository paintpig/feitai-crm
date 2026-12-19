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
public class WarehouseOtherIo {

    private Long id;
    private String ioNo;
    private String ioType;
    private Date businessDate;
    private String sourceNo;
    private String status;
    private BigDecimal totalQuantity;
    private String remark;
    private Timestamp createdAt;
    private Timestamp postedAt;
    private Long itemCount;

    @JsonIgnore
    private Long createdBy;
}
