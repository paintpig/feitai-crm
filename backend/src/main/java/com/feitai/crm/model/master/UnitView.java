package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnitView {

    private Long id;
    private String unitCode;
    private String unitName;
    private Integer decimalScale;
}
