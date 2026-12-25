package com.feitai.crm.model.profile;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class ProfileView {

    private Long userId;
    private String username;
    private String fullName;
    private String employeeNo;
    private String gender;
    private Date birthDate;
    private String mobile;
    private String email;
    private Date hireDate;
    private String employmentStatus;
    private String orgName;
    private String positionName;
    private List<ProfileRoleView> roles = new ArrayList<>();
    private List<ProfilePermissionView> permissions = new ArrayList<>();
}
