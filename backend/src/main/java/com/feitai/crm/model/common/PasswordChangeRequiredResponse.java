package com.feitai.crm.model.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PasswordChangeRequiredResponse {

    private int status;
    private String code;
    private String message;
}
