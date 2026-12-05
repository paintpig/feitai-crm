package com.feitai.crm.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.validation.Valid;

import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.service.RoleService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService service;

    public RoleController(RoleService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('role:view')")
    public List<Map<String, Object>> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('role:edit')")
    public Map<String, Object> create(@Valid @RequestBody ApiDtos.RoleRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('role:edit')")
    public Map<String, Object> update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDtos.RoleRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('role:edit')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('role:view')")
    public Set<Long> permissions(@PathVariable Long id) {
        return service.permissions(id);
    }

    @PutMapping("/{id}/permissions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('role:edit')")
    public void permissions(@PathVariable Long id, @Valid @RequestBody ApiDtos.IdListRequest request) {
        service.replacePermissions(id, request.ids);
    }
}

