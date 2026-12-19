package com.feitai.crm.model.purchase;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderForReceipt {

    private Long id;
    private Long supplierId;
    private String status;
}
