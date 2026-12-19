package com.feitai.crm.model.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationDistributionRow {

    private Long id;
    private Long parentId;
    private String name;
    private String orgType;
    private Integer levelNo;
    private Integer depth;
    private Long directCount;
    private Long totalCount;
    private Integer childrenCount;
}
