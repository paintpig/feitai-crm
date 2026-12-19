package com.feitai.crm.model.purchase;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOutstandingItem {

    private Long id;
    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
}
