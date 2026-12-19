package com.feitai.crm.service;

import com.feitai.crm.model.access.LoginResponse;
import com.feitai.crm.model.access.PermissionsView;
import com.feitai.crm.model.access.UserView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.security.JwtService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AccessService accessService;
    private final JwtService jwtService;

    public AuthService(AccessService accessService, JwtService jwtService) {
        this.accessService = accessService;
        this.jwtService = jwtService;
    }

    public LoginResponse login(String username, String password) {
        CurrentUser user = accessService.authenticate(username, password);
        return new LoginResponse(
                jwtService.issue(user.userId, user.username, user.tokenVersion),
                userView(user));
    }

    public void changePassword(
            CurrentUser user,
            String currentPassword,
            String newPassword) {
        accessService.changePassword(user, currentPassword, newPassword);
    }

    public UserView userView(CurrentUser user) {
        PermissionsView permissions = accessService.permissionsView(user);
        return new UserView(
                user.userId,
                user.employeeId,
                user.username,
                user.fullName,
                user.mustChangePassword,
                permissions.getPermissions(),
                permissions.getRoles(),
                permissions.getMenus());
    }
}

