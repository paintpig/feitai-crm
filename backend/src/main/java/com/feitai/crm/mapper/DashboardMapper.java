package com.feitai.crm.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface DashboardMapper {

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

    List<Map<String, Object>> recentEmployees();

    List<Map<String, Object>> organizationStats();
}
