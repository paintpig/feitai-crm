package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.AccessMapper;
import com.feitai.crm.mapper.GrantMapper;
import com.feitai.crm.model.access.LoginUser;
import com.feitai.crm.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthorizationBoundaryServiceTest {

    @Test
    void failedPasswordInvalidatesAuthorizationAfterLoginTransaction() {
        AccessMapper accessMapper = mock(AccessMapper.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthorizationCacheService cache = mock(AuthorizationCacheService.class);
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");

        LoginUser loginUser = new LoginUser(7L, "operator", "stored-hash", 1, 0, null);
        when(accessMapper.findLoginUser("operator")).thenReturn(loginUser);
        when(passwordEncoder.matches("wrong-password", "stored-hash")).thenReturn(false);

        AccessService service = new AccessService(accessMapper, passwordEncoder, cache);

        assertThrows(ApiException.class, () -> service.authenticate("operator", "wrong-password"));
        verify(accessMapper).registerFailedLogin(7L);
        verify(cache).invalidateAfterCommit(7L);
    }

    @Test
    void clearingAllRoleGrantsInvalidatesAuthorization() {
        GrantMapper grantMapper = mock(GrantMapper.class);
        AuthorizationCacheService cache = mock(AuthorizationCacheService.class);
        when(grantMapper.countUser(8L)).thenReturn(1);
        when(grantMapper.listGrantIds(8L)).thenReturn(Collections.emptyList());

        CurrentUser operator = new CurrentUser();
        operator.userId = 1L;
        operator.roles.add("SUPER_ADMIN");
        ApiDtos.RoleGrantRequest request = new ApiDtos.RoleGrantRequest();
        request.grants = null;

        GrantService service = new GrantService(grantMapper, cache);
        service.replace(8L, request, operator);

        verify(grantMapper).deleteUserRoles(8L);
        verify(cache).invalidateAfterCommit(8L);
    }
}
