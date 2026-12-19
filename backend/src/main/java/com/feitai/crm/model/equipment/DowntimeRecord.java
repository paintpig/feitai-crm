package com.feitai.crm.model.equipment;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DowntimeRecord {

    private Long id;
    private String downtimeNo;
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;
    private Long lineId;
    private String lineName;
    private Long shiftId;
    private String shiftName;
    private String downtimeType;
    private Timestamp startedAt;
    private Timestamp endedAt;
    private Integer durationMinutes;
    private String reason;
    private String handler;
    private Long maintenanceId;
    private String status;
    private Timestamp createdAt;
}
