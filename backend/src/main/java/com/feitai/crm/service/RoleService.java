package com.feitai.crm.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleService {

    private final JdbcTemplate jdbc;

    public RoleService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return jdbc.query(
                "SELECT r.id, r.role_code, r.role_name, r.built_in, r.status, r.remark, " +
                        "(SELECT COUNT(*) FROM sys_user_role ur WHERE ur.role_id = r.id " +
                        "AND ur.status = 1 AND ur.deleted = 0) AS user_count " +
                        "FROM sys_role r WHERE r.deleted = 0 ORDER BY r.built_in DESC, r.id",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("roleCode", rs.getString("role_code"));
                    row.put("roleName", rs.getString("role_name"));
                    row.put("builtIn", rs.getInt("built_in"));
                    row.put("status", rs.getInt("status"));
                    row.put("remark", rs.getString("remark"));
                    row.put("userCount", rs.getInt("user_count"));
                    return row;
                });
    }

    public Map<String, Object> create(ApiDtos.RoleRequest request) {
        jdbc.update(
                "INSERT INTO sys_role (role_code, role_name, built_in, status, remark) VALUES (?, ?, ?, ?, ?)",
                request.roleCode.trim(),
                request.roleName.trim(),
                Boolean.TRUE.equals(request.builtIn) ? 1 : 0,
                request.status == null ? 1 : request.status,
                request.remark);
        return findByCode(request.roleCode.trim());
    }

    public Map<String, Object> update(Long id, ApiDtos.RoleRequest request) {
        Map<String, Object> current = get(id);
        boolean builtIn = ((Number) current.get("builtIn")).intValue() == 1;
        if (builtIn && !request.roleCode.trim().equals(current.get("roleCode"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "内置角色不能修改编码");
        }
        jdbc.update(
                "UPDATE sys_role SET role_code = ?, role_name = ?, status = ?, remark = ? " +
                        "WHERE id = ? AND deleted = 0",
                request.roleCode.trim(),
                request.roleName.trim(),
                request.status == null ? 1 : request.status,
                request.remark,
                id);
        return get(id);
    }

    public void delete(Long id) {
        Map<String, Object> current = get(id);
        if (((Number) current.get("builtIn")).intValue() == 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "内置角色不能删除");
        }
        Integer grants = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE role_id = ? AND deleted = 0",
                Integer.class,
                id);
        if (grants != null && grants > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该角色仍有关联用户，不能删除");
        }
        jdbc.update("UPDATE sys_role SET deleted = 1 WHERE id = ?", id);
    }

    public Set<Long> permissions(Long roleId) {
        get(roleId);
        List<Long> ids = jdbc.queryForList(
                "SELECT permission_id FROM sys_role_permission WHERE role_id = ? AND deleted = 0",
                Long.class,
                roleId);
        return new java.util.LinkedHashSet<>(ids);
    }

    @Transactional
    public void replacePermissions(Long roleId, Set<Long> permissionIds) {
        get(roleId);
        jdbc.update("DELETE FROM sys_role_permission WHERE role_id = ?", roleId);
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                Integer count = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM sys_permission WHERE id = ? AND deleted = 0",
                        Integer.class,
                        permissionId);
                if (count != null && count > 0) {
                    jdbc.update(
                            "INSERT INTO sys_role_permission (role_id, permission_id) VALUES (?, ?)",
                            roleId,
                            permissionId);
                }
            }
        }
    }

    private Map<String, Object> findByCode(String code) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, role_code, role_name, built_in, status, remark FROM sys_role " +
                        "WHERE role_code = ? AND deleted = 0",
                code);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return toView(rows.get(0));
    }

    private Map<String, Object> get(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, role_code, role_name, built_in, status, remark FROM sys_role " +
                        "WHERE id = ? AND deleted = 0",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return toView(rows.get(0));
    }

    private Map<String, Object> toView(Map<String, Object> source) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", source.get("id"));
        row.put("roleCode", source.get("role_code"));
        row.put("roleName", source.get("role_name"));
        row.put("builtIn", source.get("built_in"));
        row.put("status", source.get("status"));
        row.put("remark", source.get("remark"));
        return row;
    }
}

