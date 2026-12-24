package com.feitai.crm.model.production;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class WorkOrderRouteStep {

    private Long id;
    private Long routeItemId;
    private Integer stepNo;
    private Long processId;
    private String processCode;
    private String processName;
    private BigDecimal standardMinutes;
    private Boolean keyStep;
    private Boolean qcStep;
    private String equipmentType;
    private String standardParameters;
    private String remark;
    private BigDecimal reportedQuantity;
}
