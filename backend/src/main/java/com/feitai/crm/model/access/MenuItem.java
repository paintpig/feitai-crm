package com.feitai.crm.model.access;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({
        "id",
        "parent_id",
        "permission_code",
        "permission_name",
        "permission_type",
        "route_path",
        "component_path",
        "icon",
        "sort_no"
})
public class MenuItem {

    private Long id;

    @JsonProperty("parent_id")
    private Long parentId;

    @JsonProperty("permission_code")
    private String permissionCode;

    @JsonProperty("permission_name")
    private String permissionName;

    @JsonProperty("permission_type")
    private String permissionType;

    @JsonProperty("route_path")
    private String routePath;

    @JsonProperty("component_path")
    private String componentPath;

    private String icon;

    @JsonProperty("sort_no")
    private Integer sortNo;
}
