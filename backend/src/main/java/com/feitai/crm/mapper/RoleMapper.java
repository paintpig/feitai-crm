package com.feitai.crm.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface RoleMapper {

    List<Map<String, Object>> list();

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

    Map<String, Object> findByCode(@Param("roleCode") String roleCode);

    Map<String, Object> find(@Param("id") Long id);
}
