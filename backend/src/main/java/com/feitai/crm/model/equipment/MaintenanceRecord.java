package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceRecord {

    private Long id;
    private String maintenanceNo;
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;
    private Long downtimeId;
    private String downtimeNo;
    private String maintenanceType;
    private Timestamp planStartTime;
    private Timestamp planEndTime;
    private Timestamp actualStartTime;
    private Timestamp actualEndTime;
    private String content;
    private String maintainer;
    private String checker;
    private Timestamp checkTime;
    private String checkResult;
    private BigDecimal costAmount;
    private String status;
    private String remark;
    private Timestamp createdAt;
}
