package com.feitai.crm.mapper;

import java.util.List;
import java.util.Collection;

import com.feitai.crm.model.role.RoleView;
import org.apache.ibatis.annotations.Param;

public interface RoleMapper {

    List<RoleView> list();

    int insert(
            @Param("roleCode") String roleCode,
            @Param("roleName") String roleName,
            @Param("builtIn") Integer builtIn,
            @Param("status") Integer status,
            @Param("remark") String remark);

    int update(
            @Param("id") Long id,
            @Param("roleCode") String roleCode,
            @Param("roleName") String roleName,
            @Param("status") Integer status,
            @Param("remark") String remark);

    Integer countGrants(@Param("id") Long id);

    int softDelete(@Param("id") Long id);

    List<Long> findPermissionIds(@Param("roleId") Long roleId);

    int deletePermissions(@Param("roleId") Long roleId);

    Integer countPermission(@Param("permissionId") Long permissionId);

    int insertPermission(
            @Param("roleId") Long roleId,
            @Param("permissionId") Long permissionId);

    RoleView findByCode(@Param("roleCode") String roleCode);

    RoleView find(@Param("id") Long id);

    List<String> findRolePermissionCodes(@Param("roleId") Long roleId);

    List<String> findPermissionCodes(@Param("permissionIds") Collection<Long> permissionIds);
}
