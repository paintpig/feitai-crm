package com.feitai.crm.controller;

import javax.validation.Valid;

import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.access.LoginResponse;
import com.feitai.crm.model.access.UserView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody ApiDtos.LoginRequest request) {
        return authService.login(request.username, request.password);
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal CurrentUser user) {
        return authService.userView(user);
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @Valid @RequestBody ApiDtos.ChangePasswordRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        authService.changePassword(user, request.currentPassword, request.newPassword);
    }
}
