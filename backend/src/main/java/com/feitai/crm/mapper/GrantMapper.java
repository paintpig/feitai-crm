package com.feitai.crm.mapper;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface GrantMapper {

    List<Map<String, Object>> listUsers();

    List<Map<String, Object>> listGrants(@Param("userId") Long userId);

    List<Long> listCustomOrgIds(@Param("grantId") Long grantId);

    Integer countUser(@Param("userId") Long userId);

    List<Long> listGrantIds(@Param("userId") Long userId);

    int deleteCustomOrgs(@Param("grantId") Long grantId);

    int deleteUserRoles(@Param("userId") Long userId);

    int insertUserRole(Map<String, Object> params);

    int insertCustomOrg(
            @Param("grantId") Long grantId,
            @Param("orgId") Long orgId);

    Integer countActiveRole(@Param("roleId") Long roleId);

    Integer countOrganization(@Param("orgId") Long orgId);
}
