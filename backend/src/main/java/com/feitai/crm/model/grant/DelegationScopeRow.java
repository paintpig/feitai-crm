package com.feitai.crm.model.grant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DelegationScopeRow {

    private Long id;
    private String dataScopeType;
    private Long grantOrgId;
}
