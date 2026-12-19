package com.feitai.crm.model.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class JwtPayload {

    private Long sub;
    private String username;
    private Integer ver;
    private Long iat;
    private Long exp;
}
