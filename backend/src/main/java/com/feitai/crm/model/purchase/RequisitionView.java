package com.feitai.crm.model.purchase;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionView {

    private Long id;
    private String reqNo;
    private Long applicantId;
    private String applicantName;
    private Date requiredDate;
    private String status;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
}
