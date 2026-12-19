package com.feitai.crm.model.access;

import java.util.List;
import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserView {

    private Long userId;
    private Long employeeId;
    private String username;
    private String fullName;
    private boolean mustChangePassword;
    private Set<String> permissions;
    private Set<String> roles;
    private List<MenuItem> menus;
}
