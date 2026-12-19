package com.feitai.crm.model.permission;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PermissionResource {

    private Long id;
    private Long parentId;
    private String permissionCode;
    private String permissionName;
    private String permissionType;
    private String routePath;
    private String componentPath;
    private String icon;
    private String httpMethod;
    private String apiPattern;
    private Integer sortNo;
    private Integer visible;
    private Integer status;
}
