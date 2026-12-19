package com.feitai.crm.model.equipment;

import java.sql.Time;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShiftReference {

    private Long id;
    private String shiftCode;
    private String shiftName;
    private Time startTime;
    private Time endTime;
}
