package com.feitai.crm.model.role;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleView {

    private Long id;
    private String roleCode;
    private String roleName;
    private Integer builtIn;
    private Integer status;
    private String remark;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long userCount;
}
