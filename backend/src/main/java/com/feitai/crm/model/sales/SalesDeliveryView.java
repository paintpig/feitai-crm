package com.feitai.crm.model.sales;

import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesDeliveryView {

    private Long id;
    private String deliveryNo;
    private Long orderId;
    private String orderNo;
    private Long customerId;
    private String customerName;
    private Date deliveryDate;
    private Long warehouseId;
    private String warehouseName;
    private String status;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
}
