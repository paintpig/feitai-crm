package com.feitai.crm.model.grant;

import java.sql.Timestamp;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleGrantView {

    private Long id;
    private Long roleId;
    private String roleCode;
    private String roleName;
    private Long grantOrgId;
    private String grantOrgName;
    private String dataScopeType;
    private Timestamp effectiveFrom;
    private Timestamp effectiveTo;
    private Integer status;
    private List<Long> customOrgIds;
}
