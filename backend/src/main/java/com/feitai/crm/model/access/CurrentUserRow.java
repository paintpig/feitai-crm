package com.feitai.crm.model.access;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CurrentUserRow {

    private Long id;
    private Long employeeId;
    private String username;
    private Integer mustChangePassword;
    private Integer tokenVersion;
    private String fullName;
}
