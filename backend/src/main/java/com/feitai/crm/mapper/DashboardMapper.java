package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.feitai.crm.model.dashboard.DashboardSummary;
import com.feitai.crm.model.dashboard.OrganizationStat;
import com.feitai.crm.model.dashboard.RecentEmployee;

public interface DashboardMapper {

    DashboardSummary summary();

    Long countEmployees();

    Long countOrganizations();

    Long countRoles();

    Long countPermissions();

    Long countActiveAccounts();

    BigDecimal inventoryValue();

    Long countLowStockLines();

    Long countPendingPurchaseOrders();

    Long countActiveWorkOrders();

    Long countPendingSalesOrders();

    List<RecentEmployee> recentEmployees();

    List<OrganizationStat> organizationStats();
}
