package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentOption {

    private Long id;
    private String equipmentCode;
    private String equipmentName;
    private String equipmentType;
    private String managerName;
    private Long lineId;
    private Integer status;
}
