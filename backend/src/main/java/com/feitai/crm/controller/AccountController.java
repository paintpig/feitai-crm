package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.account.AccountEmployeeOption;
import com.feitai.crm.model.account.AccountView;
import com.feitai.crm.model.account.ResetPasswordResponse;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.AccountService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('account:view')")
    public PageResult<AccountView> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return service.list(keyword, page, pageSize);
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAuthority('account:view')")
    public List<AccountEmployeeOption> employeeOptions(
            @RequestParam(required = false) String keyword) {
        return service.employeeOptions(keyword);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('account:edit')")
    public AccountView create(
            @Valid @RequestBody ApiDtos.AccountCreateRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.create(request, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('account:edit')")
    public AccountView update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDtos.AccountUpdateRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.update(id, request, user);
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('account:edit')")
    public ResetPasswordResponse resetPassword(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        return service.resetPassword(id, user);
    }

    @PostMapping("/{id}/force-logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('account:edit')")
    public void forceLogout(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        service.forceLogout(id, user);
    }
}
