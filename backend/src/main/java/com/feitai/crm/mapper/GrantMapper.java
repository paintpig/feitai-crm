package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.grant.ActiveRole;
import com.feitai.crm.model.grant.DelegationScopeRow;
import com.feitai.crm.model.grant.GrantUserView;
import com.feitai.crm.model.grant.UserRoleGrantView;
import com.feitai.crm.model.grant.UserRoleInsert;
import org.apache.ibatis.annotations.Param;

public interface GrantMapper {

    List<GrantUserView> listUsers();

    List<UserRoleGrantView> listGrants(@Param("userId") Long userId);

    List<Long> listCustomOrgIds(@Param("grantId") Long grantId);

    Integer countUser(@Param("userId") Long userId);

    List<Long> listGrantIds(@Param("userId") Long userId);

    int deleteCustomOrgs(@Param("grantId") Long grantId);

    int deleteUserRoles(@Param("userId") Long userId);

    int insertUserRole(UserRoleInsert params);

    int insertCustomOrg(
            @Param("grantId") Long grantId,
            @Param("orgId") Long orgId);

    ActiveRole findActiveRole(@Param("roleId") Long roleId);

    Integer countOrganization(@Param("orgId") Long orgId);

    List<String> findRolePermissionCodes(@Param("roleId") Long roleId);

    List<String> findUserPermissionCodes(@Param("userId") Long userId);

    List<DelegationScopeRow> findDelegationScopes(@Param("userId") Long userId);

    List<Long> findOrgTreeIds(@Param("grantOrgId") Long grantOrgId);

    Integer countTreeScope(
            @Param("userId") Long userId,
            @Param("targetOrgId") Long targetOrgId);
}
