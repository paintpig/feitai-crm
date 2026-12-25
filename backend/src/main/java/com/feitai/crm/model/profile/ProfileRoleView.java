package com.feitai.crm.model.profile;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileRoleView {

    private String roleCode;
    private String roleName;
    private String grantOrgName;
    private String dataScopeType;
    private String dataScopeName;
    private Timestamp effectiveFrom;
    private Timestamp effectiveTo;
    private Integer status;
}
