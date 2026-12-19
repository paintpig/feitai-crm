package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DowntimeOption {

    private Long id;
    private String downtimeNo;
    private Long equipmentId;
    private String downtimeType;
}
