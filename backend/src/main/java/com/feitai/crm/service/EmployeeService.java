package com.feitai.crm.service;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmployeeService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(
            JdbcTemplate jdbc,
            NamedParameterJdbcTemplate namedJdbc,
            PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Map<String, Object>> list(String keyword, CurrentUser currentUser) {
        ScopeContext scope = loadScope(currentUser);
        if (!scope.all && scope.orgIds.isEmpty() && !scope.selfOnly) {
            return Collections.emptyList();
        }

        StringBuilder sql = new StringBuilder(
                "SELECT e.id, e.employee_no, e.full_name, e.gender, e.birth_date, e.mobile, e.email, " +
                        "e.hire_date, e.employment_status, a.org_id, o.org_name, a.position_id, " +
                        "p.position_name, u.id AS user_id, u.username, u.status AS account_status " +
                        "FROM hr_employee e " +
                        "LEFT JOIN hr_employee_assignment a ON a.employee_id = e.id AND a.primary_flag = 1 " +
                        "AND a.status = 1 AND a.deleted = 0 " +
                        "LEFT JOIN sys_org_unit o ON o.id = a.org_id AND o.deleted = 0 " +
                        "LEFT JOIN sys_position p ON p.id = a.position_id AND p.deleted = 0 " +
                        "LEFT JOIN sys_user u ON u.employee_id = e.id AND u.deleted = 0 " +
                        "WHERE e.deleted = 0");
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (StringUtils.hasText(keyword)) {
            sql.append(" AND (e.employee_no LIKE :keyword OR e.full_name LIKE :keyword OR u.username LIKE :keyword)");
            params.addValue("keyword", "%" + keyword.trim() + "%");
        }

        if (!scope.all) {
            List<String> predicates = new ArrayList<>();
            if (scope.selfOnly && currentUser.employeeId != null) {
                predicates.add("e.id = :selfEmployeeId");
                params.addValue("selfEmployeeId", currentUser.employeeId);
            }
            if (!scope.orgIds.isEmpty()) {
                predicates.add("a.org_id IN (:orgIds)");
                params.addValue("orgIds", scope.orgIds);
            }
            if (predicates.isEmpty()) {
                return Collections.emptyList();
            }
            sql.append(" AND (").append(String.join(" OR ", predicates)).append(")");
        }
        sql.append(" ORDER BY e.employee_no");
        return namedJdbc.query(sql.toString(), params, (rs, rowNum) -> employeeRow(rs));
    }

    @Transactional
    public Map<String, Object> create(ApiDtos.EmployeeRequest request) {
        validateReferences(request.orgId, request.positionId, null);
        jdbc.update(
                "INSERT INTO hr_employee " +
                        "(employee_no, full_name, gender, birth_date, mobile, email, hire_date, employment_status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                request.employeeNo.trim(),
                request.fullName.trim(),
                request.gender,
                toDate(request.birthDate),
                request.mobile,
                request.email,
                toDate(request.hireDate),
                request.employmentStatus);
        Long employeeId = jdbc.queryForObject(
                "SELECT id FROM hr_employee WHERE employee_no = ? AND deleted = 0",
                Long.class,
                request.employeeNo.trim());
        createAssignment(employeeId, request);

        if (StringUtils.hasText(request.username)) {
            if (!StringUtils.hasText(request.initialPassword) || request.initialPassword.length() < 8) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "创建登录账号时初始密码至少 8 位");
            }
            jdbc.update(
                    "INSERT INTO sys_user " +
                            "(employee_id, username, password_hash, account_type, status, must_change_password) " +
                            "VALUES (?, ?, ?, 'EMPLOYEE', ?, 1)",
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
        if (jdbc.update(
                "UPDATE hr_employee SET employee_no = ?, full_name = ?, gender = ?, birth_date = ?, " +
                        "mobile = ?, email = ?, hire_date = ?, employment_status = ? WHERE id = ? AND deleted = 0",
                request.employeeNo.trim(),
                request.fullName.trim(),
                request.gender,
                toDate(request.birthDate),
                request.mobile,
                request.email,
                toDate(request.hireDate),
                request.employmentStatus,
                employeeId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }

        int updated = jdbc.update(
                "UPDATE hr_employee_assignment SET org_id = ?, position_id = ?, manager_employee_id = ?, " +
                        "effective_from = COALESCE(effective_from, CURRENT_DATE), status = 1 " +
                        "WHERE employee_id = ? AND primary_flag = 1 AND deleted = 0",
                request.orgId,
                request.positionId,
                request.managerEmployeeId,
                employeeId);
        if (updated == 0) {
            createAssignment(employeeId, request);
        }

        List<Long> userIds = jdbc.queryForList(
                "SELECT id FROM sys_user WHERE employee_id = ? AND deleted = 0",
                Long.class,
                employeeId);
        if (!userIds.isEmpty()) {
            jdbc.update(
                    "UPDATE sys_user SET username = COALESCE(NULLIF(?, ''), username), " +
                            "status = COALESCE(?, status) WHERE id = ?",
                    request.username,
                    request.accountStatus,
                    userIds.get(0));
        } else if (StringUtils.hasText(request.username)) {
            if (!StringUtils.hasText(request.initialPassword) || request.initialPassword.length() < 8) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "创建登录账号时初始密码至少 8 位");
            }
            jdbc.update(
                    "INSERT INTO sys_user " +
                            "(employee_id, username, password_hash, account_type, status, must_change_password) " +
                            "VALUES (?, ?, ?, 'EMPLOYEE', ?, 1)",
                    employeeId,
                    request.username.trim(),
                    passwordEncoder.encode(request.initialPassword),
                    request.accountStatus == null ? 1 : request.accountStatus);
        }
        return get(employeeId);
    }

    @Transactional
    public void delete(Long employeeId) {
        if (jdbc.update("UPDATE hr_employee SET deleted = 1, employment_status = 'TERMINATED' " +
                "WHERE id = ? AND deleted = 0", employeeId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        jdbc.update("UPDATE hr_employee_assignment SET deleted = 1, status = 0 WHERE employee_id = ?", employeeId);
        jdbc.update("UPDATE sys_user SET deleted = 1, status = 0 WHERE employee_id = ?", employeeId);
    }

    private Map<String, Object> get(Long employeeId) {
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT e.id, e.employee_no, e.full_name, e.gender, e.birth_date, e.mobile, e.email, " +
                        "e.hire_date, e.employment_status, a.org_id, o.org_name, a.position_id, " +
                        "p.position_name, u.id AS user_id, u.username, u.status AS account_status " +
                        "FROM hr_employee e " +
                        "LEFT JOIN hr_employee_assignment a ON a.employee_id = e.id AND a.primary_flag = 1 " +
                        "AND a.status = 1 AND a.deleted = 0 " +
                        "LEFT JOIN sys_org_unit o ON o.id = a.org_id AND o.deleted = 0 " +
                        "LEFT JOIN sys_position p ON p.id = a.position_id AND p.deleted = 0 " +
                        "LEFT JOIN sys_user u ON u.employee_id = e.id AND u.deleted = 0 " +
                        "WHERE e.id = ? AND e.deleted = 0",
                (rs, rowNum) -> employeeRow(rs),
                employeeId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> employeeRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", rs.getLong("id"));
        row.put("employeeNo", rs.getString("employee_no"));
        row.put("fullName", rs.getString("full_name"));
        row.put("gender", rs.getString("gender"));
        row.put("birthDate", rs.getDate("birth_date"));
        row.put("mobile", rs.getString("mobile"));
        row.put("email", rs.getString("email"));
        row.put("hireDate", rs.getDate("hire_date"));
        row.put("employmentStatus", rs.getString("employment_status"));
        row.put("orgId", nullableLong(rs, "org_id"));
        row.put("orgName", rs.getString("org_name"));
        row.put("positionId", nullableLong(rs, "position_id"));
        row.put("positionName", rs.getString("position_name"));
        row.put("userId", nullableLong(rs, "user_id"));
        row.put("username", rs.getString("username"));
        row.put("accountStatus", rs.getObject("account_status"));
        return row;
    }

    private ScopeContext loadScope(CurrentUser user) {
        List<Map<String, Object>> grants = jdbc.queryForList(
                "SELECT ur.id, ur.data_scope_type, ur.grant_org_id FROM sys_user_role ur " +
                        "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1 " +
                        "WHERE ur.user_id = ? AND ur.status = 1 AND ur.deleted = 0 " +
                        "AND (ur.effective_from IS NULL OR ur.effective_from <= NOW()) " +
                        "AND (ur.effective_to IS NULL OR ur.effective_to >= NOW())",
                user.userId);
        ScopeContext scope = new ScopeContext();
        for (Map<String, Object> grant : grants) {
            String type = String.valueOf(grant.get("data_scope_type"));
            if ("ALL".equals(type)) {
                scope.all = true;
                return scope;
            }
            if ("SELF".equals(type)) {
                scope.selfOnly = true;
                continue;
            }
            Long grantOrgId = nullableLongValue(grant.get("grant_org_id"));
            if ("ORG".equals(type) && grantOrgId != null) {
                scope.orgIds.add(grantOrgId);
            } else if ("ORG_TREE".equals(type) && grantOrgId != null) {
                List<Long> children = jdbc.queryForList(
                        "SELECT child.id FROM sys_org_unit grant_org " +
                                "JOIN sys_org_unit child ON child.tree_path LIKE CONCAT(grant_org.tree_path, '%') " +
                                "WHERE grant_org.id = ? AND child.deleted = 0",
                        Long.class,
                        grantOrgId);
                scope.orgIds.addAll(children);
            } else if ("CUSTOM".equals(type)) {
                scope.orgIds.addAll(jdbc.queryForList(
                        "SELECT org_id FROM sys_user_role_data_org WHERE user_role_id = ? AND deleted = 0",
                        Long.class,
                        ((Number) grant.get("id")).longValue()));
            }
        }
        return scope;
    }

    private void createAssignment(Long employeeId, ApiDtos.EmployeeRequest request) {
        jdbc.update(
                "INSERT INTO hr_employee_assignment " +
                        "(employee_id, org_id, position_id, manager_employee_id, primary_flag, effective_from, status) " +
                        "VALUES (?, ?, ?, ?, 1, CURRENT_DATE, 1)",
                employeeId,
                request.orgId,
                request.positionId,
                request.managerEmployeeId);
    }

    private void validateReferences(Long orgId, Long positionId, Long employeeId) {
        if (orgId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择所属组织");
        }
        Integer orgCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_org_unit WHERE id = ? AND deleted = 0", Integer.class, orgId);
        if (orgCount == null || orgCount == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "所属组织不存在");
        }
        if (positionId != null) {
            Integer positionCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_position WHERE id = ? AND deleted = 0", Integer.class, positionId);
            if (positionCount == null || positionCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "岗位不存在");
            }
        }
        if (employeeId != null) {
            Integer employeeCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM hr_employee WHERE id = ? AND deleted = 0", Integer.class, employeeId);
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

    private Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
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

