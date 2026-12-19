package com.feitai.crm.model.position;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PositionView {

    private Long id;
    private String positionCode;
    private String positionName;
    private String jobLevel;
    private Integer sortNo;
    private Integer status;
}
