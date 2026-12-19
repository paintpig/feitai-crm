package com.feitai.crm.service;

import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.PermissionMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PermissionService {

    private final PermissionMapper permissionMapper;

    public PermissionService(PermissionMapper permissionMapper) {
        this.permissionMapper = permissionMapper;
    }

    public List<Map<String, Object>> list() {
        return permissionMapper.list();
    }

    public Map<String, Object> create(ApiDtos.PermissionRequest request) {
        validateParent(request.parentId);
        permissionMapper.insert(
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
        permissionMapper.update(
                id,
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
        return get(id);
    }

    public void delete(Long id) {
        get(id);
        Integer children = permissionMapper.countChildren(id);
        if (children != null && children > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该权限存在下级资源，不能删除");
        }
        permissionMapper.softDeleteRolePermissions(id);
        permissionMapper.softDelete(id);
    }

    private void validateParent(Long parentId) {
        if (parentId != null && parentId > 0) {
            Integer count = permissionMapper.countParent(parentId);
            if (count == null || count == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级权限资源不存在");
            }
        }
    }

    private Map<String, Object> findByCode(String code) {
        Long id = permissionMapper.findIdByCode(code);
        if (id == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "权限资源不存在");
        }
        return get(id);
    }

    private Map<String, Object> get(Long id) {
        Map<String, Object> row = permissionMapper.find(id);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "权限资源不存在");
        }
        return row;
    }
}

