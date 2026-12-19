package com.feitai.crm.service;

import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.PositionMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PositionService {

    private final PositionMapper positionMapper;

    public PositionService(PositionMapper positionMapper) {
        this.positionMapper = positionMapper;
    }

    public List<Map<String, Object>> list() {
        return positionMapper.list();
    }

    public Map<String, Object> create(ApiDtos.PositionRequest request) {
        positionMapper.insert(
                request.positionCode.trim(),
                request.positionName.trim(),
                request.jobLevel,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status);
        return getByCode(request.positionCode.trim());
    }

    public Map<String, Object> update(Long id, ApiDtos.PositionRequest request) {
        if (positionMapper.update(
                id,
                request.positionCode.trim(),
                request.positionName.trim(),
                request.jobLevel,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
        return getByCode(request.positionCode.trim());
    }

    public void delete(Long id) {
        Integer count = positionMapper.countAssignments(id);
        if (count != null && count > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该岗位仍有关联员工，不能删除");
        }
        if (positionMapper.softDelete(id) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
    }

    private Map<String, Object> getByCode(String code) {
        Map<String, Object> row = positionMapper.findByCode(code);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "岗位不存在");
        }
        return row;
    }
}

