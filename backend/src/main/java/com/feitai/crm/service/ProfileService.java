package com.feitai.crm.service;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.mapper.ProfileMapper;
import com.feitai.crm.model.profile.ProfileView;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ProfileService {

    private final ProfileMapper profileMapper;

    public ProfileService(ProfileMapper profileMapper) {
        this.profileMapper = profileMapper;
    }

    public ProfileView profile(CurrentUser currentUser) {
        ProfileView profile = profileMapper.findProfile(currentUser.userId);
        if (profile == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "个人档案不存在");
        }
        profile.setRoles(profileMapper.listRoles(currentUser.userId));
        profile.setPermissions(profileMapper.listPermissions(currentUser.userId));
        return profile;
    }
}
