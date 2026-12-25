package com.feitai.crm.controller;

import com.feitai.crm.model.profile.ProfileView;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.service.ProfileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class ProfileController {

    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @GetMapping("/profile")
    @PreAuthorize("hasAuthority('profile:view')")
    public ProfileView profile(@AuthenticationPrincipal CurrentUser user) {
        return service.profile(user);
    }
}
