package com.feitai.crm.model.purchase;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseReceiptLock {

    private Long id;
    private String receiptNo;
    private Long orderId;
    private Long warehouseId;
    private String status;
}
