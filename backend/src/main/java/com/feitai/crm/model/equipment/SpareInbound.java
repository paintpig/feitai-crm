package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpareInbound {

    private Long id;
    private String inboundNo;
    private Date inboundDate;
    private String sourceType;
    private Long supplierId;
    private String supplierName;
    private String sourceNo;
    private String status;
    private BigDecimal totalAmount;
    private Timestamp postedAt;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
}
