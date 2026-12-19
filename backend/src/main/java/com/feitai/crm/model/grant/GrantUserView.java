package com.feitai.crm.model.grant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GrantUserView {

    private Long id;
    private String username;
    private Integer status;
    private Long employeeId;
    private String employeeNo;
    private String fullName;
    private String orgName;
}
