package com.feitai.crm.model.dashboard;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummary {

    private Long employees;
    private Long organizations;
    private Long roles;
    private Long permissions;
    private Long activeAccounts;
    private BigDecimal inventoryValue;
    private Long lowStockLines;
    private Long pendingPurchaseOrders;
    private Long activeWorkOrders;
    private Long pendingSalesOrders;
    private List<OrganizationDistributionRow> organizationDistribution;
    private List<OrganizationDistributionRow> organizationDistributionTree;
    private List<RecentEmployee> recentEmployees;
}
