package com.feitai.crm.model.purchase;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseSummary {

    private Long requisitions;
    private Long orders;
    private Long pendingReceipts;
}
