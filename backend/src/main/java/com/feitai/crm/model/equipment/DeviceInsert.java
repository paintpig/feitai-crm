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
public class DeviceInsert {

    private Long id;
    private String equipmentCode;
    private String equipmentName;
    private String equipmentType;
    private String specification;
    private String manufacturer;
    private Date purchaseDate;
    private Integer maintenanceCycleDays;
    private String managerName;
    private String remark;
    private Long workshopId;
    private Long lineId;
    private Integer status;
}
