package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupplierReference {

    private Long id;
    private String supplierCode;
    private String supplierName;
}
