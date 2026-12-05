package com.feitai.crm.service;

import java.util.LinkedHashMap;
import java.util.Map;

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

    public Map<String, Object> login(String username, String password) {
        CurrentUser user = accessService.authenticate(username, password);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", jwtService.issue(user.userId, user.username));
        body.put("user", userView(user));
        return body;
    }

    public Map<String, Object> userView(CurrentUser user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", user.userId);
        body.put("employeeId", user.employeeId);
        body.put("username", user.username);
        body.put("fullName", user.fullName);
        body.put("mustChangePassword", user.mustChangePassword);
        body.putAll(accessService.permissionsView(user));
        return body;
    }
}

