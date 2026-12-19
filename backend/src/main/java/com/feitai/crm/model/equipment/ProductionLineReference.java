package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionLineReference {

    private Long id;
    private String lineCode;
    private String lineName;
    private Long workshopId;
}
