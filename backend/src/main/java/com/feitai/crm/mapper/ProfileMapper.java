package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.profile.ProfilePermissionView;
import com.feitai.crm.model.profile.ProfileRoleView;
import com.feitai.crm.model.profile.ProfileView;
import org.apache.ibatis.annotations.Param;

public interface ProfileMapper {

    ProfileView findProfile(@Param("userId") Long userId);

    List<ProfileRoleView> listRoles(@Param("userId") Long userId);

    List<ProfilePermissionView> listPermissions(@Param("userId") Long userId);
}
