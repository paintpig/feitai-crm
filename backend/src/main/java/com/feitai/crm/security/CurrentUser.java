package com.feitai.crm.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class CurrentUser {

    public Long userId;
    public Long employeeId;
    public String username;
    public String fullName;
    public boolean mustChangePassword;
    public int tokenVersion;
    public Long authorizationNextChangeAt;
    public Set<String> permissions = new LinkedHashSet<>();
    public Set<String> roles = new LinkedHashSet<>();

    public Set<String> getPermissions() {
        return Collections.unmodifiableSet(permissions);
    }
}

