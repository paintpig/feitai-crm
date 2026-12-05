package com.feitai.crm.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccessService {

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public AccessService(NamedParameterJdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    public CurrentUser authenticate(String username, String rawPassword) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, password_hash, status FROM sys_user " +
                        "WHERE username = :username AND deleted = 0 LIMIT 1",
                new MapSqlParameterSource("username", username));
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        Map<String, Object> row = rows.get(0);
        if (number(row.get("status")) != 1 || !passwordEncoder.matches(rawPassword, text(row.get("password_hash")))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return loadCurrentUser(number(row.get("id")));
    }

    public CurrentUser loadCurrentUser(Long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT u.id, u.employee_id, u.username, u.must_change_password, e.full_name " +
                        "FROM sys_user u LEFT JOIN hr_employee e ON e.id = u.employee_id AND e.deleted = 0 " +
                        "WHERE u.id = :id AND u.status = 1 AND u.deleted = 0",
                new MapSqlParameterSource("id", userId));
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或已停用");
        }
        Map<String, Object> row = rows.get(0);
        CurrentUser user = new CurrentUser();
        user.userId = number(row.get("id"));
        user.employeeId = nullableNumber(row.get("employee_id"));
        user.username = text(row.get("username"));
        user.fullName = text(row.get("full_name"));
        user.mustChangePassword = number(row.get("must_change_password")) == 1;

        jdbc.query(
                "SELECT r.role_code FROM sys_user_role ur " +
                        "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1 " +
                        "WHERE ur.user_id = :userId AND ur.status = 1 AND ur.deleted = 0 " +
                        "AND (ur.effective_from IS NULL OR ur.effective_from <= NOW()) " +
                        "AND (ur.effective_to IS NULL OR ur.effective_to >= NOW())",
                new MapSqlParameterSource("userId", userId),
                rs -> {
                    user.roles.add(rs.getString("role_code"));
                });

        jdbc.query(
                "SELECT DISTINCT p.permission_code FROM sys_user_role ur " +
                        "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1 " +
                        "JOIN sys_role_permission rp ON rp.role_id = r.id AND rp.deleted = 0 " +
                        "JOIN sys_permission p ON p.id = rp.permission_id AND p.deleted = 0 AND p.status = 1 " +
                        "WHERE ur.user_id = :userId AND ur.status = 1 AND ur.deleted = 0 " +
                        "AND (ur.effective_from IS NULL OR ur.effective_from <= NOW()) " +
                        "AND (ur.effective_to IS NULL OR ur.effective_to >= NOW())",
                new MapSqlParameterSource("userId", userId),
                rs -> {
                    user.permissions.add(rs.getString("permission_code"));
                });
        return user;
    }

    public Map<String, Object> permissionsView(CurrentUser user) {
        MapSqlParameterSource params = new MapSqlParameterSource("permissions", user.permissions);
        List<Map<String, Object>> menus = user.permissions.isEmpty()
                ? Collections.emptyList()
                : jdbc.queryForList(
                        "SELECT id, parent_id, permission_code, permission_name, permission_type, " +
                                "route_path, component_path, icon, sort_no FROM sys_permission " +
                                "WHERE deleted = 0 AND status = 1 AND visible = 1 " +
                                "AND permission_type IN ('CATALOG','MENU') " +
                                "AND permission_code IN (:permissions) ORDER BY sort_no, id",
                        params);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("permissions", user.permissions);
        result.put("roles", user.roles);
        result.put("menus", menus);
        return result;
    }

    private long number(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private Long nullableNumber(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}

