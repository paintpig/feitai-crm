package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceOption {

    private Long id;
    private String maintenanceNo;
    private Long equipmentId;
    private String maintenanceType;
    private String status;
}
