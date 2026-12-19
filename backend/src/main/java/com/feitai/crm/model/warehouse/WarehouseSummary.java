package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseSummary {

    private Long stockLineCount;
    private BigDecimal totalQuantity;
    private BigDecimal availableQuantity;
    private BigDecimal frozenQuantity;
    private BigDecimal stockValue;
    private Long activeFreezeCount;
    private Long draftTransferCount;
    private Long pendingCheckCount;
    private Long draftOtherIoCount;
    private Long draftAdjustmentCount;
}
