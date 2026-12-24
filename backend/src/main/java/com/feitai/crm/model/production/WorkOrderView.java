package com.feitai.crm.model.production;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrderView {

    private Long id;
    private String workOrderNo;
    private String productionBatchNo;
    private Long sourceOrderId;
    private String sourceOrderNo;
    private Long productId;
    private String productCode;
    private String productName;
    private Long bomId;
    private String bomCode;
    private Long routeId;
    private String routeCode;
    private String routeName;
    private String routeVersion;
    private Long workshopId;
    private String workshopName;
    private Long lineId;
    private String lineName;
    private Long shiftId;
    private String shiftName;
    private BigDecimal plannedQuantity;
    private BigDecimal completedQuantity;
    private Date startDate;
    private Date dueDate;
    private String priority;
    private String status;
    private Long warehouseId;
    private String warehouseName;
    private String remark;
    private Timestamp createdAt;
    private Long materialCount;
    private Long shortageMaterialCount;
    private BigDecimal reportedQuantity;
}
