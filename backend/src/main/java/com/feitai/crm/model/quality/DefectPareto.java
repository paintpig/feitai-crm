package com.feitai.crm.model.quality;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class DefectPareto {

    private String stage;
    private String defectCode;
    private String defectDesc;
    private Long occurrences;
    private BigDecimal defectQty;
}
