package com.feitai.crm.mapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface AccessMapper {

    Map<String, Object> findLoginUser(@Param("username") String username);

    Map<String, Object> findCurrentUser(@Param("userId") Long userId);

    List<String> findRoleCodes(@Param("userId") Long userId);

    List<String> findPermissionCodes(@Param("userId") Long userId);

    List<Map<String, Object>> findMenus(@Param("permissions") Collection<String> permissions);
}
