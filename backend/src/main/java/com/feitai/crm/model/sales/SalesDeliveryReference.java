package com.feitai.crm.model.sales;

import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesDeliveryReference {

    private Long id;
    private String deliveryNo;
    private Long orderId;
    private String orderNo;
    private Long customerId;
    private String customerName;
    private Date deliveryDate;
    private String status;
}
