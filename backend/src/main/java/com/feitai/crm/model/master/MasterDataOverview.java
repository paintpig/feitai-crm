package com.feitai.crm.model.master;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MasterDataOverview {

    private List<MaterialView> materials;
    private List<SupplierView> suppliers;
    private List<CustomerView> customers;
    private List<CustomerMaterialView> customerMaterials;
    private List<WarehouseView> warehouses;
    private List<BomView> boms;
    private List<UnitView> units;
    private List<MaterialCategory> categories;
}
