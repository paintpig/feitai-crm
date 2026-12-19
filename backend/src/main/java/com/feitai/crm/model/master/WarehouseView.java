package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseView {

    private Long id;
    private String warehouseCode;
    private String warehouseName;
    private String managerName;
    private String address;
    private Integer status;
    private Long stockLineCount;
}
