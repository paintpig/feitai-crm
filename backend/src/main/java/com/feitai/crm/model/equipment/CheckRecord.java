package com.feitai.crm.model.equipment;

import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CheckRecord {

    private Long id;
    private String checkNo;
    private Date checkMonth;
    private String checker;
    private String status;
    private Timestamp confirmedAt;
    private String remark;
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;
    private Long itemCount;
    private Long ngCount;
    private Timestamp createdAt;
}
