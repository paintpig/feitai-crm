package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpareIssue {

    private Long id;
    private String issueNo;
    private Date issueDate;
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;
    private Long maintenanceId;
    private String maintenanceNo;
    private Long departmentId;
    private String departmentName;
    private String requester;
    private String status;
    private BigDecimal totalAmount;
    private Timestamp postedAt;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
}
