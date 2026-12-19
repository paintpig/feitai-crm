package com.feitai.crm.model.sales;

import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesReturnView {

    private Long id;
    private String returnNo;
    private Long deliveryId;
    private String deliveryNo;
    private Long customerId;
    private String customerName;
    private Date returnDate;
    private Long warehouseId;
    private String warehouseName;
    private String reason;
    private String status;
    private Timestamp createdAt;
    private Long itemCount;
}
