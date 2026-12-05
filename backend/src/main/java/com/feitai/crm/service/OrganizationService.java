package com.feitai.crm.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {

    private final JdbcTemplate jdbc;

    public OrganizationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return jdbc.query(
                "SELECT o.id, o.parent_id, o.org_code, o.org_name, o.org_type, o.tree_path, " +
                        "o.level_no, o.leader_employee_id, o.sort_no, o.status, e.full_name AS leader_name " +
                        "FROM sys_org_unit o LEFT JOIN hr_employee e ON e.id = o.leader_employee_id " +
                        "WHERE o.deleted = 0 ORDER BY o.level_no, o.sort_no, o.id",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("parentId", rs.getLong("parent_id"));
                    row.put("orgCode", rs.getString("org_code"));
                    row.put("orgName", rs.getString("org_name"));
                    row.put("orgType", rs.getString("org_type"));
                    row.put("treePath", rs.getString("tree_path"));
                    row.put("levelNo", rs.getInt("level_no"));
                    row.put("leaderEmployeeId", nullableLong(rs, "leader_employee_id"));
                    row.put("leaderName", rs.getString("leader_name"));
                    row.put("sortNo", rs.getInt("sort_no"));
                    row.put("status", rs.getInt("status"));
                    return row;
                });
    }

    @Transactional
    public Map<String, Object> create(ApiDtos.OrgUnitRequest request) {
        validateParent(request.parentId);
        jdbc.update(
                "INSERT INTO sys_org_unit " +
                        "(parent_id, org_code, org_name, org_type, tree_path, level_no, leader_employee_id, sort_no, status) " +
                        "VALUES (?, ?, ?, ?, '/', 1, ?, ?, ?)",
                request.parentId == null ? 0L : request.parentId,
                request.orgCode.trim(),
                request.orgName.trim(),
                request.orgType,
                request.leaderEmployeeId,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status);
        Long id = jdbc.queryForObject(
                "SELECT id FROM sys_org_unit WHERE org_code = ? AND deleted = 0",
                Long.class,
                request.orgCode.trim());
        refreshSelfPath(id, request.parentId);
        return get(id);
    }

    @Transactional
    public Map<String, Object> update(Long id, ApiDtos.OrgUnitRequest request) {
        Map<String, Object> current = get(id);
        long newParentId = request.parentId == null ? 0L : request.parentId;
        if (newParentId == id) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "组织不能设置自己为上级");
        }
        validateParent(newParentId);
        String oldPath = String.valueOf(current.get("treePath"));
        if (newParentId > 0) {
            String parentPath = jdbc.queryForObject(
                    "SELECT tree_path FROM sys_org_unit WHERE id = ? AND deleted = 0",
                    String.class,
                    newParentId);
            if (parentPath != null && parentPath.startsWith(oldPath)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "不能将组织移动到自己的下级组织中");
            }
        }

        jdbc.update(
                "UPDATE sys_org_unit SET parent_id = ?, org_code = ?, org_name = ?, org_type = ?, " +
                        "leader_employee_id = ?, sort_no = ?, status = ? WHERE id = ? AND deleted = 0",
                newParentId,
                request.orgCode.trim(),
                request.orgName.trim(),
                request.orgType,
                request.leaderEmployeeId,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status,
                id);
        refreshSelfPath(id, newParentId);
        Map<String, Object> updated = get(id);
        String newPath = String.valueOf(updated.get("treePath"));

        if (!newPath.equals(oldPath)) {
            Integer oldLevel = ((Number) current.get("levelNo")).intValue();
            Integer newLevel = ((Number) updated.get("levelNo")).intValue();
            int delta = newLevel - oldLevel;
            jdbc.update(
                    "UPDATE sys_org_unit SET " +
                            "tree_path = CONCAT(?, SUBSTRING(tree_path, CHAR_LENGTH(?) + 1)), " +
                            "level_no = level_no + ? WHERE tree_path LIKE CONCAT(?, '%') AND id <> ?",
                    newPath,
                    oldPath,
                    delta,
                    oldPath,
                    id);
        }
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        Integer children = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_org_unit WHERE parent_id = ? AND deleted = 0",
                Integer.class,
                id);
        if (children != null && children > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该组织存在下级组织，不能删除");
        }
        Integer assignments = jdbc.queryForObject(
                "SELECT COUNT(*) FROM hr_employee_assignment WHERE org_id = ? AND status = 1 AND deleted = 0",
                Integer.class,
                id);
        if (assignments != null && assignments > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该组织仍有关联员工，不能删除");
        }
        jdbc.update("UPDATE sys_org_unit SET deleted = 1 WHERE id = ?", id);
    }

    private Map<String, Object> get(Long id) {
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT o.id, o.parent_id, o.org_code, o.org_name, o.org_type, o.tree_path, " +
                        "o.level_no, o.leader_employee_id, o.sort_no, o.status, e.full_name AS leader_name " +
                        "FROM sys_org_unit o LEFT JOIN hr_employee e ON e.id = o.leader_employee_id " +
                        "WHERE o.id = ? AND o.deleted = 0",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("parentId", rs.getLong("parent_id"));
                    row.put("orgCode", rs.getString("org_code"));
                    row.put("orgName", rs.getString("org_name"));
                    row.put("orgType", rs.getString("org_type"));
                    row.put("treePath", rs.getString("tree_path"));
                    row.put("levelNo", rs.getInt("level_no"));
                    row.put("leaderEmployeeId", nullableLong(rs, "leader_employee_id"));
                    row.put("leaderName", rs.getString("leader_name"));
                    row.put("sortNo", rs.getInt("sort_no"));
                    row.put("status", rs.getInt("status"));
                    return row;
                },
                id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "组织不存在");
        }
        return rows.get(0);
    }

    private void refreshSelfPath(Long id, Long parentId) {
        String prefix = "/";
        int level = 1;
        if (parentId != null && parentId > 0) {
            List<Map<String, Object>> parent = jdbc.queryForList(
                    "SELECT tree_path, level_no FROM sys_org_unit WHERE id = ? AND deleted = 0",
                    parentId);
            if (parent.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级组织不存在");
            }
            prefix = String.valueOf(parent.get(0).get("tree_path"));
            level = ((Number) parent.get(0).get("level_no")).intValue() + 1;
        }
        jdbc.update(
                "UPDATE sys_org_unit SET tree_path = ?, level_no = ? WHERE id = ?",
                prefix + id + "/",
                level,
                id);
    }

    private void validateParent(Long parentId) {
        if (parentId != null && parentId > 0) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM sys_org_unit WHERE id = ? AND deleted = 0",
                    Integer.class,
                    parentId);
            if (count == null || count == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级组织不存在");
            }
        }
    }

    private Long nullableLong(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }
}

