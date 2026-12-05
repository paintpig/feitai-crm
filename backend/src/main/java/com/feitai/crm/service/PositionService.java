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
public class PositionService {

    private final JdbcTemplate jdbc;

    public PositionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return jdbc.query(
                "SELECT id, position_code, position_name, job_level, sort_no, status " +
                        "FROM sys_position WHERE deleted = 0 ORDER BY sort_no, id",
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("positionCode", rs.getString("position_code"));
                    row.put("positionName", rs.getString("position_name"));
                    row.put("jobLevel", rs.getString("job_level"));
                    row.put("sortNo", rs.getInt("sort_no"));
                    row.put("status", rs.getInt("status"));
                    return row;
                });
    }

    public Map<String, Object> create(ApiDtos.PositionRequest request) {
        jdbc.update(
                "INSERT INTO sys_position (position_code, position_name, job_level, sort_no, status) " +
                        "VALUES (?, ?, ?, ?, ?)",
                request.positionCode.trim(),
                request.positionName.trim(),
                request.jobLevel,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status);
        return getByCode(request.positionCode.trim());
    }

    public Map<String, Object> update(Long id, ApiDtos.PositionRequest request) {
        if (jdbc.update(
                "UPDATE sys_position SET position_code = ?, position_name = ?, job_level = ?, " +
                        "sort_no = ?, status = ? WHERE id = ? AND deleted = 0",
                request.positionCode.trim(),
                request.positionName.trim(),
                request.jobLevel,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status,
                id) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
        return getByCode(request.positionCode.trim());
    }

    public void delete(Long id) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM hr_employee_assignment WHERE position_id = ? AND status = 1 AND deleted = 0",
                Integer.class,
                id);
        if (count != null && count > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该岗位仍有关联员工，不能删除");
        }
        if (jdbc.update("UPDATE sys_position SET deleted = 1 WHERE id = ?", id) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
    }

    private Map<String, Object> getByCode(String code) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, position_code, position_name, job_level, sort_no, status " +
                        "FROM sys_position WHERE position_code = ? AND deleted = 0",
                code);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
        Map<String, Object> source = rows.get(0);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", source.get("id"));
        row.put("positionCode", source.get("position_code"));
        row.put("positionName", source.get("position_name"));
        row.put("jobLevel", source.get("job_level"));
        row.put("sortNo", source.get("sort_no"));
        row.put("status", source.get("status"));
        return row;
    }
}

