package com.feitai.crm.model.master;

import java.math.BigDecimal;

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
    private String zoneCode;
    private String zoneType;
    private String storageMethod;
    private String allowedMaterials;
    private BigDecimal temperatureMin;
    private BigDecimal temperatureMax;
    private BigDecimal humidityMin;
    private BigDecimal humidityMax;
    private String controlLevel;
    private Integer dualLockFlag;
    private Integer isolationFlag;
    private String inventoryCycle;
    private String fifoPolicy;
    private Integer dailyLedgerFlag;
    private String managementRequirement;
    private Integer status;
    private Long stockLineCount;
}
