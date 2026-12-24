package com.feitai.crm.model.production;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionReference {

    private Long id;
    private String code;
    private String name;
    private Long parentId;
}
