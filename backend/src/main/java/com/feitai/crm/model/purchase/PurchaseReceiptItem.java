package com.feitai.crm.model.purchase;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseReceiptItem {

    private Long id;
    private Long orderItemId;
    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private String batchNo;
    private Long locationId;
}
