package com.feitai.crm.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.mapper.AccessMapper;
import com.feitai.crm.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccessService {

    private final AccessMapper accessMapper;
    private final PasswordEncoder passwordEncoder;

    public AccessService(AccessMapper accessMapper, PasswordEncoder passwordEncoder) {
        this.accessMapper = accessMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public CurrentUser authenticate(String username, String rawPassword) {
        Map<String, Object> row = accessMapper.findLoginUser(username);
        if (row == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (number(row.get("status")) != 1 || !passwordEncoder.matches(rawPassword, text(row.get("passwordHash")))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return loadCurrentUser(number(row.get("id")));
    }

    public CurrentUser loadCurrentUser(Long userId) {
        Map<String, Object> row = accessMapper.findCurrentUser(userId);
        if (row == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或已停用");
        }
        CurrentUser user = new CurrentUser();
        user.userId = number(row.get("id"));
        user.employeeId = nullableNumber(row.get("employeeId"));
        user.username = text(row.get("username"));
        user.fullName = text(row.get("fullName"));
        user.mustChangePassword = number(row.get("mustChangePassword")) == 1;

        user.roles.addAll(accessMapper.findRoleCodes(userId));

        user.permissions.addAll(accessMapper.findPermissionCodes(userId));
        return user;
    }

    public Map<String, Object> permissionsView(CurrentUser user) {
        List<Map<String, Object>> menus = user.permissions.isEmpty()
                ? Collections.emptyList()
                : accessMapper.findMenus(user.permissions);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("permissions", user.permissions);
        result.put("roles", user.roles);
        result.put("menus", menus);
        return result;
    }

    private long number(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private Long nullableNumber(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}

