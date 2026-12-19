package com.feitai.crm.model.grant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActiveRole {

    private Long id;
    private String roleCode;
    private Integer builtIn;
}
