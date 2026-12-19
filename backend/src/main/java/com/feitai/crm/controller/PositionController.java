package com.feitai.crm.controller;

import java.util.List;

import javax.validation.Valid;

import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.model.position.PositionView;
import com.feitai.crm.service.PositionService;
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
@RequestMapping("/api/positions")
public class PositionController {

    private final PositionService service;

    public PositionController(PositionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('position:view')")
    public List<PositionView> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('position:edit')")
    public PositionView create(@Valid @RequestBody ApiDtos.PositionRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('position:edit')")
    public PositionView update(
            @PathVariable Long id,
            @Valid @RequestBody ApiDtos.PositionRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('position:edit')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
