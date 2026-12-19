package com.feitai.crm.model.sales;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesDeliveryLock {

    private Long id;
    private String deliveryNo;
    private Long orderId;
    private Long warehouseId;
    private String status;
}
