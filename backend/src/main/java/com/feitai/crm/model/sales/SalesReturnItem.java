package com.feitai.crm.model.sales;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesReturnItem {

    private Long id;
    private Long deliveryItemId;
    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
}
