package com.feitai.crm.mapper;

import java.util.Collection;
import java.util.List;

import com.feitai.crm.model.access.CurrentUserRow;
import com.feitai.crm.model.access.LoginUser;
import com.feitai.crm.model.access.MenuItem;
import org.apache.ibatis.annotations.Param;

public interface AccessMapper {

    LoginUser findLoginUser(@Param("username") String username);

    CurrentUserRow findCurrentUser(@Param("userId") Long userId);

    List<String> findRoleCodes(@Param("userId") Long userId);

    List<String> findPermissionCodes(@Param("userId") Long userId);

    Long findNextAuthorizationChange(@Param("userId") Long userId);

    List<MenuItem> findMenus(@Param("permissions") Collection<String> permissions);

    int registerFailedLogin(@Param("userId") Long userId);

    int registerLoginSuccess(@Param("userId") Long userId);

    int updatePassword(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash);
}
