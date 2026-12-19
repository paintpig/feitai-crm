package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaterialCategory {

    private Long id;
    private Long parentId;
    private String categoryCode;
    private String categoryName;
    private Integer levelNo;
}
