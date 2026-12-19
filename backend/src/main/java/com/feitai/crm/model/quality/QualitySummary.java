package com.feitai.crm.model.quality;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualitySummary {

    private Long totalInspections;
    private Long pendingInspections;
    private Long concludedInspections;
    private Long releasedInspections;
    private Long openDefects;
    private Long iqcPending;
    private Long ipqcPending;
    private Long fqcPending;
    private Long oqcPending;
    private BigDecimal passRate;
}
