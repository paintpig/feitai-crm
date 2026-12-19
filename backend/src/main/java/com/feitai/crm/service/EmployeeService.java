package com.feitai.crm.service;

import java.sql.Date;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.EmployeeMapper;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmployeeService {

    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(EmployeeMapper employeeMapper, PasswordEncoder passwordEncoder) {
        this.employeeMapper = employeeMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Map<String, Object>> list(String keyword, CurrentUser currentUser) {
        ScopeContext scope = loadScope(currentUser);
        if (!scope.all && scope.orgIds.isEmpty() && !scope.selfOnly) {
            return Collections.emptyList();
        }

        Long selfEmployeeId = scope.selfOnly ? currentUser.employeeId : null;
        if (!scope.all && scope.orgIds.isEmpty() && selfEmployeeId == null) {
            return Collections.emptyList();
        }
        String search = StringUtils.hasText(keyword) ? "%" + keyword.trim() + "%" : null;
        return employeeMapper.listEmployees(search, scope.all, selfEmployeeId, scope.orgIds);
    }

    @Transactional
    public Map<String, Object> create(ApiDtos.EmployeeRequest request) {
        validateReferences(request.orgId, request.positionId, null);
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
            if (!StringUtils.hasText(request.initialPassword) || request.initialPassword.length() < 8) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "创建登录账号时初始密码至少 8 位");
            }
            employeeMapper.insertUser(
                    employeeId,
                    request.username.trim(),
                    passwordEncoder.encode(request.initialPassword),
                    request.accountStatus == null ? 1 : request.accountStatus);
        }
        return get(employeeId);
    }

    @Transactional
    public Map<String, Object> update(Long employeeId, ApiDtos.EmployeeRequest request) {
        validateReferences(request.orgId, request.positionId, employeeId);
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
            if (!StringUtils.hasText(request.initialPassword) || request.initialPassword.length() < 8) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "创建登录账号时初始密码至少 8 位");
            }
            employeeMapper.insertUser(
                    employeeId,
                    request.username.trim(),
                    passwordEncoder.encode(request.initialPassword),
                    request.accountStatus == null ? 1 : request.accountStatus);
        }
        return get(employeeId);
    }

    @Transactional
    public void delete(Long employeeId) {
        if (employeeMapper.softDeleteEmployee(employeeId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        employeeMapper.softDeleteAssignments(employeeId);
        employeeMapper.softDeleteUser(employeeId);
    }

    private Map<String, Object> get(Long employeeId) {
        Map<String, Object> row = employeeMapper.findEmployee(employeeId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        return row;
    }

    private ScopeContext loadScope(CurrentUser user) {
        List<Map<String, Object>> grants = employeeMapper.findScopes(user.userId);
        ScopeContext scope = new ScopeContext();
        for (Map<String, Object> grant : grants) {
            String type = String.valueOf(grant.get("dataScopeType"));
            if ("ALL".equals(type)) {
                scope.all = true;
                return scope;
            }
            if ("SELF".equals(type)) {
                scope.selfOnly = true;
                continue;
            }
            Long grantOrgId = nullableLongValue(grant.get("grantOrgId"));
            if ("ORG".equals(type) && grantOrgId != null) {
                scope.orgIds.add(grantOrgId);
            } else if ("ORG_TREE".equals(type) && grantOrgId != null) {
                scope.orgIds.addAll(employeeMapper.findOrgTreeIds(grantOrgId));
            } else if ("CUSTOM".equals(type)) {
                scope.orgIds.addAll(employeeMapper.findCustomOrgIds(((Number) grant.get("id")).longValue()));
            }
        }
        return scope;
    }

    private void createAssignment(Long employeeId, ApiDtos.EmployeeRequest request) {
        employeeMapper.insertAssignment(
                employeeId,
                request.orgId,
                request.positionId,
                request.managerEmployeeId);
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

    private Long nullableLongValue(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private class ScopeContext {
        boolean all;
        boolean selfOnly;
        List<Long> orgIds = new ArrayList<>();
    }
}

