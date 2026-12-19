package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;

import com.feitai.crm.model.employee.EmployeeScopeRow;
import com.feitai.crm.model.employee.EmployeeView;
import org.apache.ibatis.annotations.Param;

public interface EmployeeMapper {

    List<EmployeeView> listEmployees(
            @Param("keyword") String keyword,
            @Param("all") boolean all,
            @Param("selfEmployeeId") Long selfEmployeeId,
            @Param("orgIds") List<Long> orgIds,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    long countEmployees(
            @Param("keyword") String keyword,
            @Param("all") boolean all,
            @Param("selfEmployeeId") Long selfEmployeeId,
            @Param("orgIds") List<Long> orgIds);

    int insertEmployee(
            @Param("employeeNo") String employeeNo,
            @Param("fullName") String fullName,
            @Param("gender") String gender,
            @Param("birthDate") Date birthDate,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("hireDate") Date hireDate,
            @Param("employmentStatus") String employmentStatus);

    Long findEmployeeIdByNumber(@Param("employeeNo") String employeeNo);

    int insertUser(
            @Param("employeeId") Long employeeId,
            @Param("username") String username,
            @Param("passwordHash") String passwordHash,
            @Param("accountStatus") Integer accountStatus);

    int updateEmployee(
            @Param("employeeId") Long employeeId,
            @Param("employeeNo") String employeeNo,
            @Param("fullName") String fullName,
            @Param("gender") String gender,
            @Param("birthDate") Date birthDate,
            @Param("mobile") String mobile,
            @Param("email") String email,
            @Param("hireDate") Date hireDate,
            @Param("employmentStatus") String employmentStatus);

    int updatePrimaryAssignment(
            @Param("employeeId") Long employeeId,
            @Param("orgId") Long orgId,
            @Param("positionId") Long positionId,
            @Param("managerEmployeeId") Long managerEmployeeId);

    List<Long> findUserIds(@Param("employeeId") Long employeeId);

    int updateUser(
            @Param("userId") Long userId,
            @Param("username") String username,
            @Param("accountStatus") Integer accountStatus);

    int softDeleteEmployee(@Param("employeeId") Long employeeId);

    int softDeleteAssignments(@Param("employeeId") Long employeeId);

    int softDeleteUser(@Param("employeeId") Long employeeId);

    EmployeeView findEmployee(@Param("employeeId") Long employeeId);

    List<EmployeeScopeRow> findScopes(
            @Param("userId") Long userId,
            @Param("permissionCode") String permissionCode);

    List<Long> findOrgTreeIds(@Param("grantOrgId") Long grantOrgId);

    List<Long> findCustomOrgIds(@Param("grantId") Long grantId);

    int insertAssignment(
            @Param("employeeId") Long employeeId,
            @Param("orgId") Long orgId,
            @Param("positionId") Long positionId,
            @Param("managerEmployeeId") Long managerEmployeeId);

    Integer countOrganization(@Param("orgId") Long orgId);

    Integer countPosition(@Param("positionId") Long positionId);

    Integer countEmployee(@Param("employeeId") Long employeeId);

    Long findPrimaryOrgId(@Param("employeeId") Long employeeId);

    String findEmployeeUsername(@Param("employeeId") Long employeeId);

    List<String> findEmployeePermissionCodes(@Param("employeeId") Long employeeId);
}
