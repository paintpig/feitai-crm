package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceInsert {

    private Long id;
    private String maintenanceNo;
    private Long equipmentId;
    private Long downtimeId;
    private String maintenanceType;
    private String content;
    private String maintainer;
    private Long userId;
}
