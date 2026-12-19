package com.feitai.crm.model.warehouse;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseLocation {

    private Long id;
    private Long warehouseId;
    private String locationCode;
    private String locationName;
    private Integer status;
}
