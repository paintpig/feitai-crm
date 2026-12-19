package com.feitai.crm.model.quality;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityDefectInfo {

    private String defectCode;
    private String defectDesc;
    private String applyStage;
    private String judgeLevel;
}
