package com.feitai.crm.model.employee;

import java.sql.Date;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeView {

    private Long id;
    private String employeeNo;
    private String fullName;
    private String gender;
    private Date birthDate;
    private String mobile;
    private String email;
    private Date hireDate;
    private String employmentStatus;
    private Long orgId;
    private String orgName;
    private Long positionId;
    private String positionName;
    private Long userId;
    private String username;
    private Integer accountStatus;
}
