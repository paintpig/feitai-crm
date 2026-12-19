package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpareInboundInsert {

    private Long id;
    private String inboundNo;
    private Date inboundDate;
    private String sourceType;
    private Long supplierId;
    private String sourceNo;
    private BigDecimal totalAmount;
    private String remark;
    private Long userId;
}
