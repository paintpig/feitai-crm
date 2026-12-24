package com.feitai.crm.model.quality;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityInspectionLock {

    private Long id;
    private String stage;
    private String inspectionNo;
    private String sourceNo;
    private Long sourceItemId;
    private String status;
    private String conclusion;
    private String productModel;
    private String materialBatch;
}
