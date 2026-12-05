package com.feitai.crm.service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class GrantService {

    private final JdbcTemplate jdbc;

    public GrantService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listUsers() {
        return jdbc.query(
                "SELECT u.id, u.username, u.status, u.employee_id, e.employee_no, e.full_name, " +
                        "o.org_name FROM sys_user u " +
                        "LEFT JOIN hr_employee e ON e.id = u.employee_id AND e.deleted = 0 " +
                        "LEFT JOIN hr_employee_assignment a ON a.employee_id = e.id AND a.primary_flag = 1 " +
                        "AND a.status = 1 AND a.deleted = 0 " +
                        "LEFT JOIN sys_org_unit o ON o.id = a.org_id AND o.deleted = 0 " +
                        "WHERE u.deleted = 0 ORDER BY u.id",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("username", rs.getString("username"));
                    row.put("status", rs.getInt("status"));
                    row.put("employeeId", rs.getObject("employee_id"));
                    row.put("employeeNo", rs.getString("employee_no"));
                    row.put("fullName", rs.getString("full_name"));
                    row.put("orgName", rs.getString("org_name"));
                    return row;
                });
    }

    public List<Map<String, Object>> listGrants(Long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT ur.id, ur.role_id, r.role_code, r.role_name, ur.grant_org_id, " +
                        "o.org_name AS grant_org_name, ur.data_scope_type, ur.effective_from, " +
                        "ur.effective_to, ur.status FROM sys_user_role ur " +
                        "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 " +
                        "LEFT JOIN sys_org_unit o ON o.id = ur.grant_org_id AND o.deleted = 0 " +
                        "WHERE ur.user_id = ? AND ur.deleted = 0 ORDER BY ur.id",
                userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> source : rows) {
            Map<String, Object> row = new LinkedHashMap<>();
            long grantId = ((Number) source.get("id")).longValue();
            row.put("id", grantId);
            row.put("roleId", source.get("role_id"));
            row.put("roleCode", source.get("role_code"));
            row.put("roleName", source.get("role_name"));
            row.put("grantOrgId", source.get("grant_org_id"));
            row.put("grantOrgName", source.get("grant_org_name"));
            row.put("dataScopeType", source.get("data_scope_type"));
            row.put("effectiveFrom", source.get("effective_from"));
            row.put("effectiveTo", source.get("effective_to"));
            row.put("status", source.get("status"));
            row.put(
                    "customOrgIds",
                    jdbc.queryForList(
                            "SELECT org_id FROM sys_user_role_data_org " +
                                    "WHERE user_role_id = ? AND deleted = 0 ORDER BY org_id",
                            Long.class,
                            grantId));
            result.add(row);
        }
        return result;
    }

    @Transactional
    public void replace(Long userId, ApiDtos.RoleGrantRequest request, Long operatorUserId) {
        Integer userCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE id = ? AND deleted = 0",
                Integer.class,
                userId);
        if (userCount == null || userCount == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        if (userId.equals(operatorUserId) && (request.grants == null || request.grants.isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能移除自己的全部角色授权");
        }

        List<Long> existingIds = jdbc.queryForList(
                "SELECT id FROM sys_user_role WHERE user_id = ?",
                Long.class,
                userId);
        if (!existingIds.isEmpty()) {
            for (Long grantId : existingIds) {
                jdbc.update("DELETE FROM sys_user_role_data_org WHERE user_role_id = ?", grantId);
            }
        }
        jdbc.update("DELETE FROM sys_user_role WHERE user_id = ?", userId);

        if (request.grants == null) {
            return;
        }
        for (ApiDtos.RoleGrantItem item : request.grants) {
            validateGrant(item);
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO sys_user_role " +
                                "(user_id, role_id, grant_org_id, data_scope_type, effective_from, effective_to, status) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                statement.setLong(1, userId);
                statement.setLong(2, item.roleId);
                if (item.grantOrgId == null) {
                    statement.setNull(3, java.sql.Types.BIGINT);
                } else {
                    statement.setLong(3, item.grantOrgId);
                }
                statement.setString(4, item.dataScopeType);
                statement.setTimestamp(5, toTimestamp(item.effectiveFrom));
                statement.setTimestamp(6, toTimestamp(item.effectiveTo));
                statement.setInt(7, item.status == null ? 1 : item.status);
                return statement;
            }, keyHolder);
            long grantId = keyHolder.getKey().longValue();
            if ("CUSTOM".equals(item.dataScopeType) && item.customOrgIds != null) {
                for (Long orgId : item.customOrgIds) {
                    jdbc.update(
                            "INSERT INTO sys_user_role_data_org (user_role_id, org_id) VALUES (?, ?)",
                            grantId,
                            orgId);
                }
            }
        }
    }

    private void validateGrant(ApiDtos.RoleGrantItem item) {
        Integer roleCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_role WHERE id = ? AND deleted = 0 AND status = 1",
                Integer.class,
                item.roleId);
        if (roleCount == null || roleCount == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "角色不存在或已停用");
        }
        List<String> validScopes = java.util.Arrays.asList("ALL", "ORG", "ORG_TREE", "SELF", "CUSTOM");
        if (!validScopes.contains(item.dataScopeType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "数据范围类型不正确");
        }
        if (("ORG".equals(item.dataScopeType) || "ORG_TREE".equals(item.dataScopeType))
                && item.grantOrgId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "组织和组织树范围必须指定授权组织");
        }
        if (item.grantOrgId != null) {
            Integer orgCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_org_unit WHERE id = ? AND deleted = 0",
                    Integer.class,
                    item.grantOrgId);
            if (orgCount == null || orgCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "授权组织不存在");
            }
        }
    }

    private Timestamp toTimestamp(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.length() == 16 ? value + ":00" : value;
        return Timestamp.valueOf(LocalDateTime.parse(normalized));
    }
}

