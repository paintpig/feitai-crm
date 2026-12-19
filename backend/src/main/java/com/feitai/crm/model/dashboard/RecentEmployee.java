package com.feitai.crm.model.dashboard;

import java.sql.Date;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({"id", "employee_no", "full_name", "hire_date", "org_name", "position_name"})
public class RecentEmployee {

    private Long id;

    @JsonProperty("employee_no")
    private String employeeNo;

    @JsonProperty("full_name")
    private String fullName;

    @JsonProperty("hire_date")
    private Date hireDate;

    @JsonProperty("org_name")
    private String orgName;

    @JsonProperty("position_name")
    private String positionName;
}
