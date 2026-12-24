package com.feitai.crm.model.production;

import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductionTraceability {

    private String searchBatchNo;
    private WorkOrderView workOrder;
    private List<WorkOrderRouteStep> routeSteps;
    private List<ProductionReport> reports;
    private List<ProductionIssueLot> materialLots;
    private List<ProductionFinishedLot> finishedLots;
}
