package com.feitai.crm.model.production;

import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class WorkOrderDetail extends WorkOrderView {

    private List<ProductionMaterial> materials;
    private List<ProductionReport> reports;
    private List<WorkOrderRouteStep> routeSteps;
    private List<ProductionIssueLot> issueLots;
}
