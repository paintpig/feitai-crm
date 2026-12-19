package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CheckTemplate {

    private Long id;
    private String templateCode;
    private String equipmentType;
    private String itemName;
    private String checkMethod;
    private Integer sortNo;
}
