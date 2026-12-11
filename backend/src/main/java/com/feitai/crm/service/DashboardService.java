package com.feitai.crm.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final JdbcTemplate jdbc;

    public DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> summary() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employees", count("SELECT COUNT(*) FROM hr_employee WHERE deleted = 0"));
        body.put("organizations", count("SELECT COUNT(*) FROM sys_org_unit WHERE deleted = 0 AND status = 1"));
        body.put("roles", count("SELECT COUNT(*) FROM sys_role WHERE deleted = 0 AND status = 1"));
        body.put("permissions", count("SELECT COUNT(*) FROM sys_permission WHERE deleted = 0 AND status = 1"));
        body.put("activeAccounts", count("SELECT COUNT(*) FROM sys_user WHERE deleted = 0 AND status = 1"));
        body.put(
                "inventoryValue",
                jdbc.queryForObject(
                        "SELECT COALESCE(SUM(quantity * unit_cost), 0) FROM inv_stock",
                        java.math.BigDecimal.class));
        body.put(
                "lowStockLines",
                count(
                        "SELECT COUNT(*) FROM inv_stock s JOIN erp_material m ON m.id = s.material_id " +
                                "WHERE s.quantity > 0 AND s.quantity <= m.safety_stock"));
        body.put(
                "pendingPurchaseOrders",
                count("SELECT COUNT(*) FROM pur_order WHERE status IN ('DRAFT','APPROVED')"));
        body.put(
                "activeWorkOrders",
                count("SELECT COUNT(*) FROM mo_work_order WHERE status IN ('RELEASED','IN_PROGRESS')"));
        body.put(
                "pendingSalesOrders",
                count("SELECT COUNT(*) FROM sal_order WHERE status IN ('DRAFT','APPROVED')"));
        List<Map<String, Object>> organizationTree = organizationTree();
        body.put("organizationDistribution", organizationTree);
        body.put("organizationDistributionTree", organizationTree);
        body.put(
                "recentEmployees",
                jdbc.queryForList(
                        "SELECT e.id, e.employee_no, e.full_name, e.hire_date, o.org_name, p.position_name " +
                                "FROM hr_employee e LEFT JOIN hr_employee_assignment a ON a.employee_id = e.id " +
                                "AND a.primary_flag = 1 AND a.status = 1 AND a.deleted = 0 " +
                                "LEFT JOIN sys_org_unit o ON o.id = a.org_id " +
                                "LEFT JOIN sys_position p ON p.id = a.position_id " +
                                "WHERE e.deleted = 0 ORDER BY e.id DESC LIMIT 6"));
        return body;
    }

    private Long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    private List<Map<String, Object>> organizationTree() {
        List<OrgStat> all = jdbc.query(
                "SELECT o.id, o.parent_id, o.org_name, o.org_type, o.level_no, o.sort_no, " +
                        "COUNT(a.employee_id) AS direct_count " +
                        "FROM sys_org_unit o LEFT JOIN hr_employee_assignment a " +
                        "ON a.org_id = o.id AND a.primary_flag = 1 AND a.status = 1 AND a.deleted = 0 " +
                        "WHERE o.deleted = 0 AND o.status = 1 " +
                        "GROUP BY o.id, o.parent_id, o.org_name, o.org_type, o.level_no, o.sort_no " +
                        "ORDER BY o.level_no, o.sort_no, o.id",
                (rs, rowNum) -> {
                    OrgStat stat = new OrgStat();
                    stat.id = rs.getLong("id");
                    stat.parentId = rs.getLong("parent_id");
                    stat.name = rs.getString("org_name");
                    stat.orgType = rs.getString("org_type");
                    stat.levelNo = rs.getInt("level_no");
                    stat.directCount = rs.getLong("direct_count");
                    return stat;
                });

        Map<Long, OrgStat> byId = new LinkedHashMap<>();
        for (OrgStat stat : all) {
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

