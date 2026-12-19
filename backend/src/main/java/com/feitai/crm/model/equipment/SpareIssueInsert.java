package com.feitai.crm.model.equipment;

import java.math.BigDecimal;
import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpareIssueInsert {

    private Long id;
    private String issueNo;
    private Long equipmentId;
    private Long maintenanceId;
    private Long departmentId;
    private Date issueDate;
    private String requester;
    private BigDecimal totalAmount;
    private String remark;
    private Long userId;
}
