package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupplierView {

    private Long id;
    private String supplierCode;
    private String supplierName;
    private String materialCode;
    private String contactName;
    private String mobile;
    private String email;
    private String address;
    private Integer status;
    private String remark;
}
