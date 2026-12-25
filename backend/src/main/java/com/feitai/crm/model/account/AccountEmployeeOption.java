package com.feitai.crm.model.account;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccountEmployeeOption {

    private Long id;
    private String employeeNo;
    private String fullName;
    private String orgName;
    private Boolean hasAccount;
}
