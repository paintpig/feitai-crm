package com.feitai.crm.model.production;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionSummary {

    private Long draft;
    private Long released;
    private Long inProgress;
    private Long completed;
}
