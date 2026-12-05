package com.feitai.crm.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class PermissionService {

    private final JdbcTemplate jdbc;

    public PermissionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return jdbc.query(
                "SELECT id, parent_id, permission_code, permission_name, permission_type, route_path, " +
                        "component_path, icon, http_method, api_pattern, sort_no, visible, status " +
                        "FROM sys_permission WHERE deleted = 0 ORDER BY sort_no, id",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("parentId", rs.getLong("parent_id"));
                    row.put("permissionCode", rs.getString("permission_code"));
                    row.put("permissionName", rs.getString("permission_name"));
                    row.put("permissionType", rs.getString("permission_type"));
                    row.put("routePath", rs.getString("route_path"));
                    row.put("componentPath", rs.getString("component_path"));
                    row.put("icon", rs.getString("icon"));
                    row.put("httpMethod", rs.getString("http_method"));
                    row.put("apiPattern", rs.getString("api_pattern"));
                    row.put("sortNo", rs.getInt("sort_no"));
                    row.put("visible", rs.getInt("visible"));
                    row.put("status", rs.getInt("status"));
                    return row;
                });
    }

    public Map<String, Object> create(ApiDtos.PermissionRequest request) {
        validateParent(request.parentId);
        jdbc.update(
                "INSERT INTO sys_permission " +
                        "(parent_id, permission_code, permission_name, permission_type, route_path, " +
                        "component_path, icon, http_method, api_pattern, sort_no, visible, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                request.parentId == null ? 0L : request.parentId,
                request.permissionCode.trim(),
                request.permissionName.trim(),
                request.permissionType,
                request.routePath,
                request.componentPath,
                request.icon,
                request.httpMethod,
                request.apiPattern,
                request.sortNo == null ? 0 : request.sortNo,
                request.visible == null ? 1 : request.visible,
                request.status == null ? 1 : request.status);
        return findByCode(request.permissionCode.trim());
    }

    public Map<String, Object> update(Long id, ApiDtos.PermissionRequest request) {
        get(id);
        validateParent(request.parentId);
        if (request.parentId != null && request.parentId.equals(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "权限不能设置自己为上级");
        }
        jdbc.update(
                "UPDATE sys_permission SET parent_id = ?, permission_code = ?, permission_name = ?, " +
                        "permission_type = ?, route_path = ?, component_path = ?, icon = ?, " +
                        "http_method = ?, api_pattern = ?, sort_no = ?, visible = ?, status = ? " +
                        "WHERE id = ? AND deleted = 0",
                request.parentId == null ? 0L : request.parentId,
                request.permissionCode.trim(),
                request.permissionName.trim(),
                request.permissionType,
                request.routePath,
                request.componentPath,
                request.icon,
                request.httpMethod,
                request.apiPattern,
                request.sortNo == null ? 0 : request.sortNo,
                request.visible == null ? 1 : request.visible,
                request.status == null ? 1 : request.status,
                id);
        return get(id);
    }

    public void delete(Long id) {
        get(id);
        Integer children = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_permission WHERE parent_id = ? AND deleted = 0",
                Integer.class,
                id);
        if (children != null && children > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该权限存在下级资源，不能删除");
        }
        jdbc.update("UPDATE sys_role_permission SET deleted = 1 WHERE permission_id = ?", id);
        jdbc.update("UPDATE sys_permission SET deleted = 1 WHERE id = ?", id);
    }

    private void validateParent(Long parentId) {
        if (parentId != null && parentId > 0) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_permission WHERE id = ? AND deleted = 0",
                    Integer.class,
                    parentId);
            if (count == null || count == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级权限资源不存在");
            }
        }
    }

    private Map<String, Object> findByCode(String code) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND deleted = 0",
                code);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "权限资源不存在");
        }
        return get(((Number) rows.get(0).get("id")).longValue());
    }

    private Map<String, Object> get(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, parent_id, permission_code, permission_name, permission_type, route_path, " +
                        "component_path, icon, http_method, api_pattern, sort_no, visible, status " +
                        "FROM sys_permission WHERE id = ? AND deleted = 0",
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "权限资源不存在");
        }
        Map<String, Object> source = rows.get(0);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", source.get("id"));
        row.put("parentId", source.get("parent_id"));
        row.put("permissionCode", source.get("permission_code"));
        row.put("permissionName", source.get("permission_name"));
        row.put("permissionType", source.get("permission_type"));
        row.put("routePath", source.get("route_path"));
        row.put("componentPath", source.get("component_path"));
        row.put("icon", source.get("icon"));
        row.put("httpMethod", source.get("http_method"));
        row.put("apiPattern", source.get("api_pattern"));
        row.put("sortNo", source.get("sort_no"));
        row.put("visible", source.get("visible"));
        row.put("status", source.get("status"));
        return row;
    }
}

