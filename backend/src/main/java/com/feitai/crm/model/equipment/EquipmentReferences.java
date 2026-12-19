package com.feitai.crm.model.equipment;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentReferences {

    private List<WorkshopReference> workshops;
    private List<ProductionLineReference> lines;
    private List<ShiftReference> shifts;
    private List<WarehouseReference> warehouses;
    private List<LocationReference> locations;
    private List<DepartmentReference> departments;
    private List<SupplierReference> suppliers;
    private List<EquipmentOption> equipmentOptions;
    private List<SparePartOption> sparePartOptions;
    private List<EquipmentDevice> attentionDevices;
    private List<DowntimeOption> openDowntimeOptions;
    private List<MaintenanceOption> maintenanceOptions;
}
