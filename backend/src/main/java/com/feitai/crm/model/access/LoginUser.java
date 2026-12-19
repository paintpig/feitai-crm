package com.feitai.crm.model.access;

import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long id;
    private String username;
    private String passwordHash;
    private Integer status;
    private Integer failedLoginCount;
    private Timestamp lockedUntil;
}
