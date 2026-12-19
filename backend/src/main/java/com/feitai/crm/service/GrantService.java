package com.feitai.crm.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.GrantMapper;
import com.feitai.crm.model.grant.ActiveRole;
import com.feitai.crm.model.grant.DelegationScopeRow;
import com.feitai.crm.model.grant.GrantUserView;
import com.feitai.crm.model.grant.UserRoleGrantView;
import com.feitai.crm.model.grant.UserRoleInsert;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class GrantService {

    private final GrantMapper grantMapper;
    private final AuthorizationCacheService authorizationCache;

    public GrantService(
            GrantMapper grantMapper,
            AuthorizationCacheService authorizationCache) {
        this.grantMapper = grantMapper;
        this.authorizationCache = authorizationCache;
    }

    public List<GrantUserView> listUsers() {
        return grantMapper.listUsers();
    }

    public List<UserRoleGrantView> listGrants(Long userId) {
        List<UserRoleGrantView> rows = grantMapper.listGrants(userId);
        for (UserRoleGrantView row : rows) {
            row.setCustomOrgIds(grantMapper.listCustomOrgIds(row.getId()));
        }
        return rows;
    }

    @Transactional
    public void replace(Long userId, ApiDtos.RoleGrantRequest request, CurrentUser operator) {
        Integer userCount = grantMapper.countUser(userId);
        if (userCount == null || userCount == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        if (userId.equals(operator.userId) && (request.grants == null || request.grants.isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能移除自己的全部角色授权");
        }
        if (!isSuperAdmin(operator) && userId.equals(operator.userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能修改自己的角色授权");
        }
        validateDelegationTarget(userId, operator);
        DelegationScope delegationScope = loadDelegationScope(operator);

        if (request.grants != null) {
            for (ApiDtos.RoleGrantItem item : request.grants) {
                validateGrant(item, operator, delegationScope);
            }
        }

        List<Long> existingIds = grantMapper.listGrantIds(userId);
        if (!existingIds.isEmpty()) {
            for (Long grantId : existingIds) {
                grantMapper.deleteCustomOrgs(grantId);
            }
        }
        grantMapper.deleteUserRoles(userId);

        if (request.grants == null) {
            authorizationCache.invalidateAfterCommit(userId);
            return;
        }
        for (ApiDtos.RoleGrantItem item : request.grants) {
            UserRoleInsert grant = new UserRoleInsert(
                    null,
                    userId,
                    item.roleId,
                    item.grantOrgId,
                    item.dataScopeType,
                    toTimestamp(item.effectiveFrom),
                    toTimestamp(item.effectiveTo),
                    item.status == null ? 1 : item.status);
            grantMapper.insertUserRole(grant);
            long grantId = grant.getId();
            if ("CUSTOM".equals(item.dataScopeType) && item.customOrgIds != null) {
                for (Long orgId : item.customOrgIds) {
                    grantMapper.insertCustomOrg(grantId, orgId);
                }
            }
        }
        authorizationCache.invalidateAfterCommit(userId);
    }

    private void validateGrant(
            ApiDtos.RoleGrantItem item,
            CurrentUser operator,
            DelegationScope delegationScope) {
        ActiveRole role = grantMapper.findActiveRole(item.roleId);
        if (role == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "角色不存在或已停用");
        }
        if (!isSuperAdmin(operator)) {
            boolean builtIn = role.getBuiltIn() != null && role.getBuiltIn() == 1;
            if (builtIn) {
                throw new ApiException(HttpStatus.FORBIDDEN, "非超级管理员不能授予内置角色");
            }
            List<String> rolePermissions = grantMapper.findRolePermissionCodes(item.roleId);
            if (!operator.permissions.containsAll(rolePermissions)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "不能授予当前账号未拥有的权限");
            }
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
            Integer orgCount = grantMapper.countOrganization(item.grantOrgId);
            if (orgCount == null || orgCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "授权组织不存在");
            }
        }
        if ("CUSTOM".equals(item.dataScopeType) && item.customOrgIds != null) {
            for (Long orgId : item.customOrgIds) {
                Integer orgCount = grantMapper.countOrganization(orgId);
                if (orgCount == null || orgCount == 0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "自定义范围包含不存在的组织");
                }
            }
        }
        requireScopeWithinDelegation(item, operator, delegationScope);
    }

    private void requireScopeWithinDelegation(
            ApiDtos.RoleGrantItem item,
            CurrentUser operator,
            DelegationScope scope) {
        if (scope.all || "SELF".equals(item.dataScopeType)) {
            return;
        }
        if ("ALL".equals(item.dataScopeType)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能授予超过当前账号的数据范围");
        }
        if ("ORG".equals(item.dataScopeType)
                && !scope.orgIds.contains(item.grantOrgId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "授权组织超过当前账号的数据范围");
        }
        if ("ORG_TREE".equals(item.dataScopeType)) {
            Integer count = grantMapper.countTreeScope(operator.userId, item.grantOrgId);
            if (count == null || count == 0) {
                throw new ApiException(HttpStatus.FORBIDDEN, "组织树范围超过当前账号的数据范围");
            }
        }
        if ("CUSTOM".equals(item.dataScopeType) && item.customOrgIds != null
                && !scope.orgIds.containsAll(item.customOrgIds)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "自定义组织范围超过当前账号的数据范围");
        }
    }

    private DelegationScope loadDelegationScope(CurrentUser operator) {
        DelegationScope scope = new DelegationScope();
        if (isSuperAdmin(operator)) {
            scope.all = true;
            return scope;
        }
        List<DelegationScopeRow> grants = grantMapper.findDelegationScopes(operator.userId);
        for (DelegationScopeRow grant : grants) {
            String type = grant.getDataScopeType();
            if ("ALL".equals(type)) {
                scope.all = true;
                return scope;
            }
            Long grantOrgId = grant.getGrantOrgId();
            if ("ORG".equals(type) && grantOrgId != null) {
                scope.orgIds.add(grantOrgId);
            } else if ("ORG_TREE".equals(type) && grantOrgId != null) {
                scope.orgIds.addAll(grantMapper.findOrgTreeIds(grantOrgId));
            } else if ("CUSTOM".equals(type)) {
                scope.orgIds.addAll(grantMapper.listCustomOrgIds(grant.getId()));
            }
        }
        return scope;
    }

    private void validateDelegationTarget(Long userId, CurrentUser operator) {
        if (isSuperAdmin(operator)) {
            return;
        }
        List<String> targetPermissions = grantMapper.findUserPermissionCodes(userId);
        if (!operator.permissions.containsAll(targetPermissions)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能修改权限高于当前账号的用户授权");
        }
    }

    private boolean isSuperAdmin(CurrentUser user) {
        return user.roles.contains("SUPER_ADMIN");
    }

    private Timestamp toTimestamp(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.length() == 16 ? value + ":00" : value;
        return Timestamp.valueOf(LocalDateTime.parse(normalized));
    }

    private static final class DelegationScope {
        private boolean all;
        private final Set<Long> orgIds = new LinkedHashSet<>();
    }
}

