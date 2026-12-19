package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.grant.GrantUserView;
import com.feitai.crm.model.grant.UserRoleGrantView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.GrantService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grants")
public class GrantController {

    private final GrantService service;

    public GrantController(GrantService service) {
        this.service = service;
    }

    @GetMapping("/users")
    @PreAuthorize("hasAuthority('grant:view')")
    public List<GrantUserView> users() {
        return service.listUsers();
    }

    @GetMapping("/users/{userId}")
    @PreAuthorize("hasAuthority('grant:view')")
    public List<UserRoleGrantView> grants(@PathVariable Long userId) {
        return service.listGrants(userId);
    }

    @PutMapping("/users/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('grant:edit')")
    public void replace(
            @PathVariable Long userId,
            @Valid @RequestBody ApiDtos.RoleGrantRequest request,
            @AuthenticationPrincipal CurrentUser currentUser) {
        service.replace(userId, request, currentUser);
    }
}

