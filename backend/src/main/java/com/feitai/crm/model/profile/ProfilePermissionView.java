package com.feitai.crm.model.profile;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfilePermissionView {

    private String permissionCode;
    private String permissionName;
    private String permissionType;
}
