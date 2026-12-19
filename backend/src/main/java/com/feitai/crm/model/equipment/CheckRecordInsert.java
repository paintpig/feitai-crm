package com.feitai.crm.model.equipment;

import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckRecordInsert {

    private Long id;
    private String checkNo;
    private Long equipmentId;
    private Date month;
    private String checker;
    private String remark;
    private Long userId;
}
