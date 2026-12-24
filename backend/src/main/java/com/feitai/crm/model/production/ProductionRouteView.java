package com.feitai.crm.model.production;

import java.sql.Date;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductionRouteView {

    private Long id;
    private String routeCode;
    private String routeName;
    private Long productId;
    private String productCode;
    private String productName;
    private String versionNo;
    private Date effectiveDate;
    private Date expiryDate;
    private Long workshopId;
    private String workshopName;
    private Long lineId;
    private String lineName;
    private Integer status;
    private String remark;
    private List<ProductionRouteItemView> items;
}
