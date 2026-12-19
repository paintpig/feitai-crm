package com.feitai.crm.model.sales;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesOrderView {

    private Long id;
    private String orderNo;
    private Long customerId;
    private String customerName;
    private Date orderDate;
    private Date deliveryDate;
    private String status;
    private BigDecimal totalAmount;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
    private BigDecimal deliveredQuantity;
}
