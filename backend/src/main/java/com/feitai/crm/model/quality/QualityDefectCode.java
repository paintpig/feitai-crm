package com.feitai.crm.model.quality;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityDefectCode {

    private Long id;
    private String defectCode;
    private String defectCategory;
    private String defectDesc;
    private String applyStage;
    private String judgeLevel;
    private Integer status;
    private String remark;
}
