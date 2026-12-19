package com.feitai.crm.model.equipment;

import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentDevice {

    private Long id;
    private String equipmentCode;
    private String equipmentName;
    private String equipmentType;
    private String specification;
    private String manufacturer;
    private Date purchaseDate;
    private Integer maintenanceCycleDays;
    private Date lastMaintenanceDate;
    private Date nextMaintenanceDate;
    private Integer overdue;
    private String managerName;
    private Integer status;
    private String statusName;
    private Long workshopId;
    private String workshopName;
    private Long lineId;
    private String lineName;
    private String remark;
}
