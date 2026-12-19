package com.feitai.crm.model.warehouse;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseCheck {

    private Long id;
    private String checkNo;
    private Date checkDate;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationName;
    private String status;
    private BigDecimal totalActual;
    private BigDecimal totalDifference;
    private String remark;
    private Timestamp createdAt;
    private Timestamp submittedAt;
    private Timestamp postedAt;
    private Long itemCount;

    @Builder.Default
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<WarehouseCheckUnitTotal> unitTotals = new ArrayList<>();

    @JsonIgnore
    private Long createdBy;

    @JsonIgnore
    private Long submittedBy;
}
