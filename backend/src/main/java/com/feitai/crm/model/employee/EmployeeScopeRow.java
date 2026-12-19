package com.feitai.crm.model.employee;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeScopeRow {

    private Long id;
    private String dataScopeType;
    private Long grantOrgId;
}
