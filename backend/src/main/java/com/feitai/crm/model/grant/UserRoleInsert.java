package com.feitai.crm.model.grant;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleInsert {

    private Long id;
    private Long userId;
    private Long roleId;
    private Long grantOrgId;
    private String dataScopeType;
    private Timestamp effectiveFrom;
    private Timestamp effectiveTo;
    private Integer status;
}
