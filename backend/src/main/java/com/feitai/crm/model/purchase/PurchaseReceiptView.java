package com.feitai.crm.model.purchase;

import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseReceiptView {

    private Long id;
    private String receiptNo;
    private Long orderId;
    private String orderNo;
    private Long supplierId;
    private String supplierName;
    private Date receiptDate;
    private Long warehouseId;
    private String warehouseName;
    private String status;
    private String remark;
    private Timestamp createdAt;
    private Long itemCount;
}
