package com.feitai.crm.model.equipment;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DowntimeInsert {

    private Long id;
    private String downtimeNo;
    private Long equipmentId;
    private Long lineId;
    private Long shiftId;
    private String downtimeType;
    private Timestamp startedAt;
    private String reason;
    private String handler;
    private Long userId;
}
