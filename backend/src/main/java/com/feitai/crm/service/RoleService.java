package com.feitai.crm.service;

import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.RoleMapper;
import com.feitai.crm.model.role.RoleView;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleService {

    private final RoleMapper roleMapper;
    private final AuthorizationCacheService authorizationCache;

    public RoleService(
            RoleMapper roleMapper,
            AuthorizationCacheService authorizationCache) {
        this.roleMapper = roleMapper;
        this.authorizationCache = authorizationCache;
    }

    public List<RoleView> list() {
        return roleMapper.list();
    }

    public RoleView create(ApiDtos.RoleRequest request, CurrentUser operator) {
        roleMapper.insert(
                request.roleCode.trim(),
                request.roleName.trim(),
                0,
                request.status == null ? 1 : request.status,
                request.remark);
        return findByCode(request.roleCode.trim());
    }

    public RoleView update(Long id, ApiDtos.RoleRequest request, CurrentUser operator) {
        RoleView current = get(id);
        boolean builtIn = current.getBuiltIn() != null && current.getBuiltIn() == 1;
        if (isSuperAdminRole(current) && !Integer.valueOf(1).equals(request.status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "超级管理员角色不能停用");
        }
        if (!isSuperAdmin(operator) && builtIn) {
            throw new ApiException(HttpStatus.FORBIDDEN, "非超级管理员不能修改内置角色");
        }
        requireRoleWithinCapability(id, operator);
        if (builtIn && !request.roleCode.trim().equals(current.getRoleCode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "内置角色不能修改编码");
        }
        roleMapper.update(
                id,
                request.roleCode.trim(),
                request.roleName.trim(),
                request.status == null ? 1 : request.status,
                request.remark);
        authorizationCache.invalidateAllAfterCommit();
        return get(id);
    }

    public void delete(Long id, CurrentUser operator) {
        RoleView current = get(id);
        if (current.getBuiltIn() != null && current.getBuiltIn() == 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "内置角色不能删除");
        }
        requireRoleWithinCapability(id, operator);
        Integer grants = roleMapper.countGrants(id);
        if (grants != null && grants > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该角色仍有关联用户，不能删除");
        }
        roleMapper.softDelete(id);
        authorizationCache.invalidateAllAfterCommit();
    }

    public Set<Long> permissions(Long roleId) {
        get(roleId);
        return new java.util.LinkedHashSet<>(roleMapper.findPermissionIds(roleId));
    }

    @Transactional
    public void replacePermissions(Long roleId, Set<Long> permissionIds, CurrentUser operator) {
        RoleView role = get(roleId);
        if (isSuperAdminRole(role)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "超级管理员权限由系统保护，不能修改");
        }
        boolean builtIn = role.getBuiltIn() != null && role.getBuiltIn() == 1;
        if (!isSuperAdmin(operator) && builtIn) {
            throw new ApiException(HttpStatus.FORBIDDEN, "非超级管理员不能修改内置角色权限");
        }
        requireRoleWithinCapability(roleId, operator);

        Set<Long> requestedIds = permissionIds == null ? new LinkedHashSet<>() : permissionIds;
        if (!requestedIds.isEmpty()) {
            List<String> requestedCodes = roleMapper.findPermissionCodes(requestedIds);
            if (requestedCodes.size() != requestedIds.size()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "包含不存在或已停用的权限资源");
            }
            if (!isSuperAdmin(operator)
                    && !operator.permissions.containsAll(requestedCodes)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "不能授予当前账号未拥有的权限");
            }
        }

        roleMapper.deletePermissions(roleId);
        for (Long permissionId : requestedIds) {
            Integer count = roleMapper.countPermission(permissionId);
            if (count != null && count > 0) {
                roleMapper.insertPermission(roleId, permissionId);
            }
        }
        authorizationCache.invalidateAllAfterCommit();
    }

    private void requireRoleWithinCapability(Long roleId, CurrentUser operator) {
        if (isSuperAdmin(operator)) {
            return;
        }
        List<String> rolePermissions = roleMapper.findRolePermissionCodes(roleId);
        if (!operator.permissions.containsAll(rolePermissions)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能管理权限高于当前账号的角色");
        }
    }

    private boolean isSuperAdmin(CurrentUser user) {
        return user.roles.contains("SUPER_ADMIN");
    }

    private boolean isSuperAdminRole(RoleView role) {
        return "SUPER_ADMIN".equals(role.getRoleCode());
    }

    private RoleView findByCode(String code) {
        RoleView row = roleMapper.findByCode(code);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return row;
    }

    private RoleView get(Long id) {
        RoleView row = roleMapper.find(id);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "角色不存在");
        }
        return row;
    }
}

