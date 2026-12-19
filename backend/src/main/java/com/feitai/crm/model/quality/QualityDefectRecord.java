package com.feitai.crm.model.quality;

import java.math.BigDecimal;
import java.sql.Timestamp;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityDefectRecord {

    private Long id;
    private String stage;
    private String orderNo;
    private Long orderItemId;
    private String itemSource;
    private String productModel;
    private String materialBatch;
    private String defectCode;
    private String defectDesc;
    private BigDecimal defectQty;
    private Timestamp discoverTime;
    private String handlerCode;
    private String disposalCode;
    private String recordStatus;
    private Integer dutyType;
    private String dutyName;
    private String remark;
}
