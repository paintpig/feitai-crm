package com.feitai.crm.model.master;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerView {

    private Long id;
    private String customerCode;
    private String customerName;
    private String contactName;
    private String mobile;
    private String email;
    private String address;
    private BigDecimal creditLimit;
    private Integer status;
    private String remark;
}
