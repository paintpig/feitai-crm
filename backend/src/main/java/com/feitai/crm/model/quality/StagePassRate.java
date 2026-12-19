package com.feitai.crm.model.quality;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StagePassRate {

    private String stage;
    private Long total;
    private Long passed;
    private BigDecimal passRate;
}
