package com.feitai.crm.model.organization;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationView {

    private Long id;
    private Long parentId;
    private String orgCode;
    private String orgName;
    private String orgType;
    private String treePath;
    private Integer levelNo;
    private Long leaderEmployeeId;
    private Integer sortNo;
    private Integer status;
    private String leaderName;
}
