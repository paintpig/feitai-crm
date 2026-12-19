package com.feitai.crm.model.sales;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesReturnLock {

    private Long id;
    private String returnNo;
    private Long warehouseId;
    private String status;
}
