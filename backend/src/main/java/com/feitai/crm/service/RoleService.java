package com.feitai.crm.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.RoleMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleService {

    private final RoleMapper roleMapper;

    public RoleService(RoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    public List<Map<String, Object>> list() {
        return roleMapper.list();
    }

    public Map<String, Object> create(ApiDtos.RoleRequest request) {
        roleMapper.insert(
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
        roleMapper.update(
                id,
                request.roleCode.trim(),
                request.roleName.trim(),
                request.status == null ? 1 : request.status,
                request.remark);
        return get(id);
    }

    public void delete(Long id) {
        Map<String, Object> current = get(id);
        if (((Number) current.get("builtIn")).intValue() == 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "内置角色不能删除");
        }
        Integer grants = roleMapper.countGrants(id);
        if (grants != null && grants > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该角色仍有关联用户，不能删除");
        }
        roleMapper.softDelete(id);
    }

    public Set<Long> permissions(Long roleId) {
        get(roleId);
        return new java.util.LinkedHashSet<>(roleMapper.findPermissionIds(roleId));
    }

    @Transactional
    public void replacePermissions(Long roleId, Set<Long> permissionIds) {
        get(roleId);
        roleMapper.deletePermissions(roleId);
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                Integer count = roleMapper.countPermission(permissionId);
                if (count != null && count > 0) {
                    roleMapper.insertPermission(roleId, permissionId);
                }
            }
        }
    }

    private Map<String, Object> findByCode(String code) {
        Map<String, Object> row = roleMapper.findByCode(code);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return row;
    }

    private Map<String, Object> get(Long id) {
        Map<String, Object> row = roleMapper.find(id);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return row;
    }
}

