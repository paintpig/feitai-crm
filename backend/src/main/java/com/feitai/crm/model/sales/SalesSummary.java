package com.feitai.crm.model.sales;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesSummary {

    private Long orders;
    private Long pendingDeliveries;
    private Long returns;
}
