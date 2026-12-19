package com.feitai.crm.service;

import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.mapper.AccessMapper;
import com.feitai.crm.model.access.CurrentUserRow;
import com.feitai.crm.model.access.LoginUser;
import com.feitai.crm.model.access.MenuItem;
import com.feitai.crm.model.access.PermissionsView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.security.PasswordPolicy;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AccessService {

    private final AccessMapper accessMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationCacheService authorizationCache;
    private final String dummyPasswordHash;

    public AccessService(
            AccessMapper accessMapper,
            PasswordEncoder passwordEncoder,
            AuthorizationCacheService authorizationCache) {
        this.accessMapper = accessMapper;
        this.passwordEncoder = passwordEncoder;
        this.authorizationCache = authorizationCache;
        this.dummyPasswordHash = passwordEncoder.encode("Feitai-Dummy-Password-Do-Not-Use");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public CurrentUser authenticate(String username, String rawPassword) {
        String normalizedUsername = username == null ? "" : username.trim();
        LoginUser row = accessMapper.findLoginUser(normalizedUsername);
        if (row == null) {
            passwordEncoder.matches(rawPassword, dummyPasswordHash);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }

        Long userId = row.getId();
        if (row.getLockedUntil() != null
                && row.getLockedUntil().after(new java.sql.Timestamp(System.currentTimeMillis()))) {
            throw new ApiException(HttpStatus.LOCKED, "账号暂时锁定，请稍后重试");
        }

        boolean passwordMatches = passwordEncoder.matches(rawPassword, row.getPasswordHash());
        if (row.getStatus() == null || row.getStatus() != 1) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!passwordMatches) {
            accessMapper.registerFailedLogin(userId);
            authorizationCache.invalidateAfterCommit(userId);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }

        accessMapper.registerLoginSuccess(userId);
        authorizationCache.invalidate(userId);
        return loadCurrentUser(userId);
    }

    public CurrentUser loadCurrentUser(Long userId) {
        return authorizationCache.get(userId, () -> loadCurrentUserFromDatabase(userId));
    }

    private CurrentUser loadCurrentUserFromDatabase(Long userId) {
        CurrentUserRow row = accessMapper.findCurrentUser(userId);
        if (row == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或已停用");
        }
        CurrentUser user = new CurrentUser();
        user.userId = row.getId();
        user.employeeId = row.getEmployeeId();
        user.username = row.getUsername();
        user.fullName = row.getFullName();
        user.mustChangePassword =
                row.getMustChangePassword() != null && row.getMustChangePassword() == 1;
        user.tokenVersion = row.getTokenVersion() == null ? 0 : row.getTokenVersion();
        user.authorizationNextChangeAt = accessMapper.findNextAuthorizationChange(userId);

        user.roles.addAll(accessMapper.findRoleCodes(userId));

        user.permissions.addAll(accessMapper.findPermissionCodes(userId));
        return user;
    }

    public PermissionsView permissionsView(CurrentUser user) {
        List<MenuItem> menus = user.permissions.isEmpty()
                ? Collections.emptyList()
                : accessMapper.findMenus(user.permissions);
        return new PermissionsView(user.permissions, user.roles, menus);
    }

    @Transactional
    public void changePassword(CurrentUser currentUser, String currentPassword, String newPassword) {
        if (!StringUtils.hasText(newPassword) || !PasswordPolicy.hasValidLength(newPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "新密码长度必须为 12-72 位");
        }
        if (PasswordPolicy.isLegacyDefault(newPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "新密码不能使用历史默认密码");
        }
        if (newPassword.equals(currentPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "新密码不能与当前密码相同");
        }
        LoginUser row = accessMapper.findLoginUser(currentUser.username);
        if (row == null || row.getStatus() == null || row.getStatus() != 1) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或已停用");
        }
        if (!passwordEncoder.matches(currentPassword, row.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前密码不正确");
        }
        accessMapper.updatePassword(currentUser.userId, passwordEncoder.encode(newPassword));
        authorizationCache.invalidate(currentUser.userId);
    }
}

