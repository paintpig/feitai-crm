package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.organization.OrganizationView;
import com.feitai.crm.service.OrganizationService;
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
@RequestMapping("/api/org-units")
public class OrganizationController {

    private final OrganizationService service;

    public OrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('organization:view')")
    public List<OrganizationView> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('organization:edit')")
    public OrganizationView create(@Valid @RequestBody ApiDtos.OrgUnitRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('organization:edit')")
    public OrganizationView update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDtos.OrgUnitRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('organization:edit')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}

