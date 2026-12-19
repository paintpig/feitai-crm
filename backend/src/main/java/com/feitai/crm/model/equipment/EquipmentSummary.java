package com.feitai.crm.model.equipment;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentSummary {

    private Long totalDevices;
    private Long normalDevices;
    private Long maintenanceDevices;
    private Long stoppedDevices;
    private Long openDowntime;
    private Long pendingMaintenance;
    private Long overdueMaintenance;
    private Long lowSpareParts;
    private BigDecimal downtimeMinutesMonth;
    private Long checkNgCountMonth;
}
