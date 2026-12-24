package com.feitai.crm.model.quality;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QualityInspectionDetail extends QualityInspectionView {

    private Long planId;
    private String planCode;
    private String planName;
    private Integer planVersion;
    private Long sourceId;
    private Long sourceItemId;
    private String process;
    private String shift;
    private String machineNo;
    private String workOrderNo;
    private String poNo;
    private String receiptNo;
    private String deliveryNo;
    private String soNo;
    private String supplierCode;
    private String supplierName;
    private String customerCode;
    private String customerName;
    private String productModel;
    private String materialCode;
    private String materialName;
    private String brand;
    private String caseSpec;
    private String reviewerCode;
    private String remark;
    private List<QualityInspectionItem> items = new ArrayList<>();
}
