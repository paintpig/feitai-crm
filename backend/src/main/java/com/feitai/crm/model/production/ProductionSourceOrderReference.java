package com.feitai.crm.model.production;

import java.sql.Date;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductionSourceOrderReference {

    private Long id;
    private String orderNo;
    private String customerName;
    private Date orderDate;
    private Date deliveryDate;
    private String status;
}
