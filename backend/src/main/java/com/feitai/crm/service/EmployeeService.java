package com.feitai.crm.service;

import java.sql.Date;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.EmployeeMapper;
import com.feitai.crm.model.employee.EmployeeScopeRow;
import com.feitai.crm.model.employee.EmployeeView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.security.PasswordPolicy;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmployeeService {

    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationCacheService authorizationCache;

    public EmployeeService(
            EmployeeMapper employeeMapper,
            PasswordEncoder passwordEncoder,
            AuthorizationCacheService authorizationCache) {
        this.employeeMapper = employeeMapper;
        this.passwordEncoder = passwordEncoder;
        this.authorizationCache = authorizationCache;
    }

    public PageResult<EmployeeView> list(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize,
            CurrentUser currentUser) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        ScopeContext scope = loadScope(currentUser, "employee:view");
        if (!scope.all && scope.orgIds.isEmpty() && !scope.selfOnly) {
            return new PageResult<>(Collections.emptyList(), 0, page, pageSize);
        }

        Long selfEmployeeId = scope.selfOnly ? currentUser.employeeId : null;
        if (!scope.all && scope.orgIds.isEmpty() && selfEmployeeId == null) {
            return new PageResult<>(Collections.emptyList(), 0, page, pageSize);
        }
        String search = StringUtils.hasText(keyword) ? "%" + keyword.trim() + "%" : null;
        long total = employeeMapper.countEmployees(search, scope.all, selfEmployeeId, scope.orgIds);
        List<EmployeeView> items = employeeMapper.listEmployees(
                search,
                scope.all,
                selfEmployeeId,
                scope.orgIds,
                PageParams.offset(page, pageSize),
                pageSize);
        return new PageResult<>(items, total, page, pageSize);
    }

    @Transactional
    public EmployeeView create(ApiDtos.EmployeeRequest request, CurrentUser currentUser) {
        validateReferences(request.orgId, request.positionId, null);
        requireWriteScope(currentUser, request.orgId);
        employeeMapper.insertEmployee(
                request.employeeNo.trim(),
                request.fullName.trim(),
                request.gender,
                toDate(request.birthDate),
                request.mobile,
                request.email,
                toDate(request.hireDate),
                request.employmentStatus);
        Long employeeId = employeeMapper.findEmployeeIdByNumber(request.employeeNo.trim());
        createAssignment(employeeId, request);

        if (StringUtils.hasText(request.username)) {
            requireInitialPassword(request.initialPassword);
            employeeMapper.insertUser(
                    employeeId,
                    request.username.trim(),
                    passwordEncoder.encode(request.initialPassword),
                    request.accountStatus == null ? 1 : request.accountStatus);
        }
        authorizationCache.invalidateAllAfterCommit();
        return get(employeeId);
    }

    @Transactional
    public EmployeeView update(
            Long employeeId,
            ApiDtos.EmployeeRequest request,
            CurrentUser currentUser) {
        Long existingOrgId = employeeMapper.findPrimaryOrgId(employeeId);
        if (existingOrgId == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在或缺少主组织");
        }
        requireWriteScope(currentUser, existingOrgId);
        requireTargetWithinCapability(employeeId, currentUser);
        validateReferences(request.orgId, request.positionId, employeeId);
        requireWriteScope(currentUser, request.orgId);
        if (employeeMapper.updateEmployee(
                employeeId,
                request.employeeNo.trim(),
                request.fullName.trim(),
                request.gender,
                toDate(request.birthDate),
                request.mobile,
                request.email,
                toDate(request.hireDate),
                request.employmentStatus) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }

        int updated = employeeMapper.updatePrimaryAssignment(
                employeeId,
                request.orgId,
                request.positionId,
                request.managerEmployeeId);
        if (updated == 0) {
            createAssignment(employeeId, request);
        }

        List<Long> userIds = employeeMapper.findUserIds(employeeId);
        if (!userIds.isEmpty()) {
            employeeMapper.updateUser(
                    userIds.get(0),
                    request.username,
                    request.accountStatus);
        } else if (StringUtils.hasText(request.username)) {
            requireInitialPassword(request.initialPassword);
            employeeMapper.insertUser(
                    employeeId,
                    request.username.trim(),
                    passwordEncoder.encode(request.initialPassword),
                    request.accountStatus == null ? 1 : request.accountStatus);
        }
        authorizationCache.invalidateAllAfterCommit();
        return get(employeeId);
    }

    @Transactional
    public void delete(Long employeeId, CurrentUser currentUser) {
        if (currentUser.employeeId != null && currentUser.employeeId.equals(employeeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能删除当前登录账号");
        }
        Long existingOrgId = employeeMapper.findPrimaryOrgId(employeeId);
        if (existingOrgId == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在或缺少主组织");
        }
        requireWriteScope(currentUser, existingOrgId);
        requireTargetWithinCapability(employeeId, currentUser);
        if (employeeMapper.softDeleteEmployee(employeeId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        employeeMapper.softDeleteAssignments(employeeId);
        employeeMapper.softDeleteUser(employeeId);
        authorizationCache.invalidateAllAfterCommit();
    }

    private EmployeeView get(Long employeeId) {
        EmployeeView row = employeeMapper.findEmployee(employeeId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        return row;
    }

    private ScopeContext loadScope(CurrentUser user, String permissionCode) {
        List<EmployeeScopeRow> grants = employeeMapper.findScopes(user.userId, permissionCode);
        ScopeContext scope = new ScopeContext();
        for (EmployeeScopeRow grant : grants) {
            String type = grant.getDataScopeType();
            if ("ALL".equals(type)) {
                scope.all = true;
                return scope;
            }
            if ("SELF".equals(type)) {
                scope.selfOnly = true;
                continue;
            }
            Long grantOrgId = grant.getGrantOrgId();
            if ("ORG".equals(type) && grantOrgId != null) {
                scope.orgIds.add(grantOrgId);
            } else if ("ORG_TREE".equals(type) && grantOrgId != null) {
                scope.orgIds.addAll(employeeMapper.findOrgTreeIds(grantOrgId));
            } else if ("CUSTOM".equals(type)) {
                scope.orgIds.addAll(employeeMapper.findCustomOrgIds(grant.getId()));
            }
        }
        return scope;
    }

    private void requireWriteScope(CurrentUser user, Long orgId) {
        ScopeContext scope = loadScope(user, "employee:edit");
        if (orgId == null || (!scope.all && !scope.orgIds.contains(orgId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能维护当前组织范围内的员工");
        }
    }

    private void requireTargetWithinCapability(Long employeeId, CurrentUser user) {
        if (user.roles.contains("SUPER_ADMIN")) {
            return;
        }
        if ("admin".equals(employeeMapper.findEmployeeUsername(employeeId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能修改系统引导管理员账号");
        }
        List<String> targetPermissions = employeeMapper.findEmployeePermissionCodes(employeeId);
        if (!user.permissions.containsAll(targetPermissions)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能修改权限高于当前账号的员工账号");
        }
    }

    private void createAssignment(Long employeeId, ApiDtos.EmployeeRequest request) {
        employeeMapper.insertAssignment(
                employeeId,
                request.orgId,
                request.positionId,
                request.managerEmployeeId);
    }

    private void requireInitialPassword(String password) {
        if (!StringUtils.hasText(password) || !PasswordPolicy.hasValidLength(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "创建登录账号时初始密码长度必须为 12-72 位");
        }
        if (PasswordPolicy.isLegacyDefault(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "初始密码不能使用历史默认密码");
        }
    }

    private void validateReferences(Long orgId, Long positionId, Long employeeId) {
        if (orgId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择所属组织");
        }
        Integer orgCount = employeeMapper.countOrganization(orgId);
        if (orgCount == null || orgCount == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "所属组织不存在");
        }
        if (positionId != null) {
            Integer positionCount = employeeMapper.countPosition(positionId);
            if (positionCount == null || positionCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "岗位不存在");
            }
        }
        if (employeeId != null) {
            Integer employeeCount = employeeMapper.countEmployee(employeeId);
            if (employeeCount == null || employeeCount == 0) {
                throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
            }
        }
    }

    private Date toDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return Date.valueOf(value);
    }

    private class ScopeContext {
        boolean all;
        boolean selfOnly;
        List<Long> orgIds = new ArrayList<>();
    }
}

