package com.feitai.crm.model.purchase;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderReference {

    private Long id;
    private String orderNo;
    private Long supplierId;
    private String supplierName;
    private Date orderDate;
    private Date expectedDate;
    private String status;
    private BigDecimal totalAmount;
}
