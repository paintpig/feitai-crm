package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LocationReference {

    private Long id;
    private Long warehouseId;
    private String locationCode;
    private String locationName;
}
