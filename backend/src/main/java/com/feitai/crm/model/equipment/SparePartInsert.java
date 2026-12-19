package com.feitai.crm.model.equipment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SparePartInsert {

    private Long id;
    private String partCode;
    private String partName;
    private Long materialId;
    private String spareType;
    private String equipmentType;
    private String brand;
    private Long supplierId;
    private Integer status;
    private String remark;
}
