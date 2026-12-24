package com.feitai.crm.model.production;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionWorkOrderLock {

    private Long id;
    private String workOrderNo;
    private String productionBatchNo;
    private Long productId;
    private BigDecimal plannedQuantity;
    private BigDecimal completedQuantity;
    private Long warehouseId;
    private Long routeId;
    private String routeVersion;
    private Long workshopId;
    private Long lineId;
    private Long shiftId;
    private String status;
}
