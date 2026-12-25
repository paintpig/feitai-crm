package com.feitai.crm.dto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public final class ApiDtos {

    private ApiDtos() {
    }

    public static class LoginRequest {
        @NotBlank(message = "不能为空")
        public String username;

        @NotBlank(message = "不能为空")
        public String password;
    }

    public static class ChangePasswordRequest {
        @NotBlank(message = "不能为空")
        public String currentPassword;

        @NotBlank(message = "不能为空")
        @Size(min = 12, max = 72, message = "长度必须为 12-72 位")
        public String newPassword;
    }

    public static class OrgUnitRequest {
        public Long parentId = 0L;

        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String orgCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String orgName;

        @NotBlank(message = "不能为空")
        @Pattern(regexp = "COMPANY|DEPARTMENT|TEAM", message = "必须为 COMPANY、DEPARTMENT 或 TEAM")
        public String orgType = "DEPARTMENT";

        public Long leaderEmployeeId;
        public Integer sortNo = 0;
        public Integer status = 1;
    }

    public static class PositionRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String positionCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String positionName;

        public String jobLevel;
        public Integer sortNo = 0;
        public Integer status = 1;
    }

    public static class EmployeeRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 32)
        public String employeeNo;

        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String fullName;

        public String gender;
        public String birthDate;
        public String mobile;

        @Email(message = "格式不正确")
        public String email;

        public String hireDate;
        public String employmentStatus = "ACTIVE";
        public Long orgId;
        public Long positionId;
        public Long managerEmployeeId;
    }

    public static class AccountCreateRequest {
        @NotNull(message = "不能为空")
        public Long employeeId;

        @NotBlank(message = "不能为空")
        @Size(max = 64)
        @Pattern(
                regexp = "^[a-zA-Z][a-zA-Z0-9_.-]{2,63}$",
                message = "需以字母开头且至少 3 位")
        public String username;

        @NotBlank(message = "不能为空")
        @Size(min = 12, max = 72, message = "长度必须为 12-72 位")
        public String initialPassword;

        public Integer status = 1;
    }

    public static class AccountUpdateRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        @Pattern(
                regexp = "^[a-zA-Z][a-zA-Z0-9_.-]{2,63}$",
                message = "需以字母开头且至少 3 位")
        public String username;

        public Integer status = 1;
    }

    public static class RoleRequest {
        @NotBlank(message = "不能为空")
        @Size(max = 64)
        public String roleCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String roleName;

        public Boolean builtIn = false;
        public Integer status = 1;
        public String remark;
    }

    public static class PermissionRequest {
        public Long parentId = 0L;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String permissionCode;

        @NotBlank(message = "不能为空")
        @Size(max = 128)
        public String permissionName;

        @NotBlank(message = "不能为空")
        @Pattern(regexp = "CATALOG|MENU|ACTION|API|FIELD", message = "权限类型不正确")
        public String permissionType;

        public String routePath;
        public String componentPath;
        public String icon;
        public String httpMethod;
        public String apiPattern;
        public Integer sortNo = 0;
        public Integer visible = 1;
        public Integer status = 1;
    }

    public static class IdListRequest {
        @NotNull(message = "不能为空")
        public Set<Long> ids = new HashSet<>();
    }

    public static class RoleGrantItem {
        @NotNull(message = "不能为空")
        public Long roleId;

        public Long grantOrgId;
        public String dataScopeType = "SELF";
        public List<Long> customOrgIds = new ArrayList<>();
        public String effectiveFrom;
        public String effectiveTo;
        public Integer status = 1;
    }

    public static class RoleGrantRequest {
        @NotNull(message = "不能为空")
        public List<RoleGrantItem> grants = new ArrayList<>();
    }
}

