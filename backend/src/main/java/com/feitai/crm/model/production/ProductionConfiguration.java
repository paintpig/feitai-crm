package com.feitai.crm.model.production;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionConfiguration {

    private List<ProductionRouteView> routes;
    private List<ProductionReference> processes;
    private List<ProductionReference> workshops;
    private List<ProductionReference> lines;
    private List<ProductionReference> shifts;
    private List<ProductionReference> equipment;
}
