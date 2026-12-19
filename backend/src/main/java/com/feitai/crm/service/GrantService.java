package com.feitai.crm.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.GrantMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class GrantService {

    private final GrantMapper grantMapper;

    public GrantService(GrantMapper grantMapper) {
        this.grantMapper = grantMapper;
    }

    public List<Map<String, Object>> listUsers() {
        return grantMapper.listUsers();
    }

    public List<Map<String, Object>> listGrants(Long userId) {
        List<Map<String, Object>> rows = grantMapper.listGrants(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> source : rows) {
            Map<String, Object> row = new LinkedHashMap<>();
            long grantId = ((Number) source.get("id")).longValue();
            row.put("id", grantId);
            row.put("roleId", source.get("roleId"));
            row.put("roleCode", source.get("roleCode"));
            row.put("roleName", source.get("roleName"));
            row.put("grantOrgId", source.get("grantOrgId"));
            row.put("grantOrgName", source.get("grantOrgName"));
            row.put("dataScopeType", source.get("dataScopeType"));
            row.put("effectiveFrom", source.get("effectiveFrom"));
            row.put("effectiveTo", source.get("effectiveTo"));
            row.put("status", source.get("status"));
            row.put("customOrgIds", grantMapper.listCustomOrgIds(grantId));
            result.add(row);
        }
        return result;
    }

    @Transactional
    public void replace(Long userId, ApiDtos.RoleGrantRequest request, Long operatorUserId) {
        Integer userCount = grantMapper.countUser(userId);
        if (userCount == null || userCount == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        if (userId.equals(operatorUserId) && (request.grants == null || request.grants.isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能移除自己的全部角色授权");
        }

        List<Long> existingIds = grantMapper.listGrantIds(userId);
        if (!existingIds.isEmpty()) {
            for (Long grantId : existingIds) {
                grantMapper.deleteCustomOrgs(grantId);
            }
        }
        grantMapper.deleteUserRoles(userId);

        if (request.grants == null) {
            return;
        }
        for (ApiDtos.RoleGrantItem item : request.grants) {
            validateGrant(item);
            Map<String, Object> grant = new LinkedHashMap<>();
            grant.put("userId", userId);
            grant.put("roleId", item.roleId);
            grant.put("grantOrgId", item.grantOrgId);
            grant.put("dataScopeType", item.dataScopeType);
            grant.put("effectiveFrom", toTimestamp(item.effectiveFrom));
            grant.put("effectiveTo", toTimestamp(item.effectiveTo));
            grant.put("status", item.status == null ? 1 : item.status);
            grantMapper.insertUserRole(grant);
            long grantId = ((Number) grant.get("id")).longValue();
            if ("CUSTOM".equals(item.dataScopeType) && item.customOrgIds != null) {
                for (Long orgId : item.customOrgIds) {
                    grantMapper.insertCustomOrg(grantId, orgId);
                }
            }
        }
    }

    private void validateGrant(ApiDtos.RoleGrantItem item) {
        Integer roleCount = grantMapper.countActiveRole(item.roleId);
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
            Integer orgCount = grantMapper.countOrganization(item.grantOrgId);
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

