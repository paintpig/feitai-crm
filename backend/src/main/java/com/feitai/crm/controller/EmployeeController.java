package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.employee.EmployeeView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.EmployeeService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/employees")
public class EmployeeController {

    private final EmployeeService service;

    public EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('employee:view')")
    public PageResult<EmployeeView> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @AuthenticationPrincipal CurrentUser user) {
        return service.list(keyword, page, pageSize, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('employee:edit')")
    public EmployeeView create(
            @Valid @RequestBody ApiDtos.EmployeeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.create(request, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('employee:edit')")
    public EmployeeView update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDtos.EmployeeRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.update(id, request, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('employee:edit')")
    public void delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user) {
        service.delete(id, user);
    }
}
