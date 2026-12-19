package com.feitai.crm.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.mapper.DashboardMapper;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final DashboardMapper dashboardMapper;

    public DashboardService(DashboardMapper dashboardMapper) {
        this.dashboardMapper = dashboardMapper;
    }

    public Map<String, Object> summary() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employees", dashboardMapper.countEmployees());
        body.put("organizations", dashboardMapper.countOrganizations());
        body.put("roles", dashboardMapper.countRoles());
        body.put("permissions", dashboardMapper.countPermissions());
        body.put("activeAccounts", dashboardMapper.countActiveAccounts());
        body.put("inventoryValue", dashboardMapper.inventoryValue());
        body.put("lowStockLines", dashboardMapper.countLowStockLines());
        body.put("pendingPurchaseOrders", dashboardMapper.countPendingPurchaseOrders());
        body.put("activeWorkOrders", dashboardMapper.countActiveWorkOrders());
        body.put("pendingSalesOrders", dashboardMapper.countPendingSalesOrders());
        List<Map<String, Object>> organizationTree = organizationTree();
        body.put("organizationDistribution", organizationTree);
        body.put("organizationDistributionTree", organizationTree);
        body.put("recentEmployees", dashboardMapper.recentEmployees());
        return body;
    }

    private List<Map<String, Object>> organizationTree() {
        Map<Long, OrgStat> byId = new LinkedHashMap<>();
        List<OrgStat> all = new ArrayList<>();
        for (Map<String, Object> row : dashboardMapper.organizationStats()) {
            OrgStat stat = new OrgStat();
            stat.id = ((Number) row.get("id")).longValue();
            stat.parentId = ((Number) row.get("parent_id")).longValue();
            stat.name = String.valueOf(row.get("org_name"));
            stat.orgType = String.valueOf(row.get("org_type"));
            stat.levelNo = ((Number) row.get("level_no")).intValue();
            stat.directCount = ((Number) row.get("direct_count")).longValue();
            all.add(stat);
            byId.put(stat.id, stat);
        }
        List<OrgStat> roots = new ArrayList<>();
        for (OrgStat stat : all) {
            OrgStat parent = byId.get(stat.parentId);
            if (parent == null) {
                roots.add(stat);
            } else {
                parent.children.add(stat);
            }
        }

        List<Map<String, Object>> flattened = new ArrayList<>();
        for (OrgStat root : roots) {
            flatten(root, 0, flattened);
        }
        return flattened;
    }

    private long calculateTotal(OrgStat stat) {
        long total = stat.directCount;
        for (OrgStat child : stat.children) {
            total += calculateTotal(child);
        }
        return total;
    }

    private void flatten(OrgStat stat, int depth, List<Map<String, Object>> result) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", stat.id);
        row.put("parentId", stat.parentId);
        row.put("name", stat.name);
        row.put("orgType", stat.orgType);
        row.put("levelNo", stat.levelNo);
        row.put("depth", depth);
        row.put("directCount", stat.directCount);
        row.put("totalCount", calculateTotal(stat));
        row.put("childrenCount", stat.children.size());
        result.add(row);
        for (OrgStat child : stat.children) {
            flatten(child, depth + 1, result);
        }
    }

    private static class OrgStat {
        long id;
        long parentId;
        String name;
        String orgType;
        int levelNo;
        long directCount;
        List<OrgStat> children = new ArrayList<>();
    }
}

