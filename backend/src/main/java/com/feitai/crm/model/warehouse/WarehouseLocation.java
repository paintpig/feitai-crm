package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;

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
    private String zoneCode;
    private String aisleNo;
    private String rackNo;
    private String levelNo;
    private String binNo;
    private BigDecimal temperatureMin;
    private BigDecimal temperatureMax;
    private BigDecimal humidityMin;
    private BigDecimal humidityMax;
    private String controlLevel;
    private Integer hazardousFlag;
    private Integer isolationFlag;
    private Integer lockRequiredFlag;
    private BigDecimal capacityQuantity;
    private String inventoryCycle;
    private Integer status;
}
