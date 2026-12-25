package com.feitai.crm.model.account;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccountView {

    private Long id;
    private Long employeeId;
    private String employeeNo;
    private String fullName;
    private String orgName;
    private String username;
    private Integer status;
    private Boolean mustChangePassword;
    private Timestamp lockedUntil;
    private Timestamp lastLoginAt;
    private Timestamp createdAt;
}
