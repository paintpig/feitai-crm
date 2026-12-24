package com.feitai.crm.model.master;

import java.sql.Date;
import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BomView {

    private Long id;
    private String bomCode;
    private Long productId;
    private String productCode;
    private String productName;
    private String versionNo;
    private String status;
    private Date effectiveDate;
    private BigDecimal baseOutputQuantity;
    private String processSpec;
    private String specialRequirement;
    private String remark;
    private Long itemCount;
}
