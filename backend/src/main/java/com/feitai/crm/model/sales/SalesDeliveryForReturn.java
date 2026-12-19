package com.feitai.crm.model.sales;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesDeliveryForReturn {

    private Long id;
    private Long customerId;
    private String status;
}
