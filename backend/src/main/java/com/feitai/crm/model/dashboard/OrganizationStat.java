package com.feitai.crm.model.dashboard;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationStat {

    private Long id;
    private Long parentId;
    private String name;
    private String orgType;
    private Integer levelNo;
    private Long directCount;
    private List<OrganizationStat> children = new ArrayList<>();
}
