package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.access.LoginUser;
import org.apache.ibatis.annotations.Param;

public interface AdminBootstrapMapper {

    Long findOrganizationId(@Param("orgCode") String orgCode);

    Long findPositionId(@Param("positionCode") String positionCode);

    Long findRoleId(@Param("roleCode") String roleCode);

    List<Long> findAdminEmployees();

    int insertAdminEmployee();

    Long findAdminEmployeeId();

    Integer countEmployeeAssignment(@Param("employeeId") Long employeeId);

    int insertEmployeeAssignment(
            @Param("employeeId") Long employeeId,
            @Param("orgId") Long orgId,
            @Param("positionId") Long positionId);

    LoginUser findAdminUser();

    int insertAdminUser(
            @Param("employeeId") Long employeeId,
            @Param("passwordHash") String passwordHash);

    Long findAdminUserId();

    int updateAdminPassword(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash);

    Integer countGrant(
            @Param("userId") Long userId,
            @Param("roleId") Long roleId);

    int insertGrant(
            @Param("userId") Long userId,
            @Param("roleId") Long roleId,
            @Param("companyId") Long companyId);
}
