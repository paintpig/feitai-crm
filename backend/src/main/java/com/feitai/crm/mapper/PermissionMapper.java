package com.feitai.crm.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface PermissionMapper {

    List<Map<String, Object>> list();

    int insert(
            @Param("parentId") Long parentId,
            @Param("permissionCode") String permissionCode,
            @Param("permissionName") String permissionName,
            @Param("permissionType") String permissionType,
            @Param("routePath") String routePath,
            @Param("componentPath") String componentPath,
            @Param("icon") String icon,
            @Param("httpMethod") String httpMethod,
            @Param("apiPattern") String apiPattern,
            @Param("sortNo") Integer sortNo,
            @Param("visible") Integer visible,
            @Param("status") Integer status);

    int update(
            @Param("id") Long id,
            @Param("parentId") Long parentId,
            @Param("permissionCode") String permissionCode,
            @Param("permissionName") String permissionName,
            @Param("permissionType") String permissionType,
            @Param("routePath") String routePath,
            @Param("componentPath") String componentPath,
            @Param("icon") String icon,
            @Param("httpMethod") String httpMethod,
            @Param("apiPattern") String apiPattern,
            @Param("sortNo") Integer sortNo,
            @Param("visible") Integer visible,
            @Param("status") Integer status);

    Integer countChildren(@Param("id") Long id);

    int softDeleteRolePermissions(@Param("id") Long id);

    int softDelete(@Param("id") Long id);

    Integer countParent(@Param("parentId") Long parentId);

    Long findIdByCode(@Param("permissionCode") String permissionCode);

    Map<String, Object> find(@Param("id") Long id);
}
