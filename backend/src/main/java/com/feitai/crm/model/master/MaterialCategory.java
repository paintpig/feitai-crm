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
    private String categoryPath;
    private String parentName;
    private String defaultWarehouseZone;
    private String matFlag;
    private Integer sortNo;
    private Integer status;
    private Integer childCount;
    private Integer materialCount;
    private String remark;

    private String catCode;
    private Long subId;
    private String thirdCode;
    private Integer isDeleted;
    private java.time.LocalDateTime createdAt;
    private java.time.LocalDateTime updatedAt;
}
