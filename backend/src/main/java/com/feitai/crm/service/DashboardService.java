package com.feitai.crm.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.feitai.crm.mapper.DashboardMapper;
import com.feitai.crm.model.dashboard.DashboardSummary;
import com.feitai.crm.model.dashboard.OrganizationDistributionRow;
import com.feitai.crm.model.dashboard.OrganizationStat;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final DashboardMapper dashboardMapper;

    public DashboardService(DashboardMapper dashboardMapper) {
        this.dashboardMapper = dashboardMapper;
    }

    public DashboardSummary summary() {
        DashboardSummary body = dashboardMapper.summary();
        if (body == null) {
            body = new DashboardSummary();
        }
        List<OrganizationDistributionRow> organizationTree = organizationTree();
        body.setOrganizationDistribution(organizationTree);
        body.setOrganizationDistributionTree(organizationTree);
        body.setRecentEmployees(dashboardMapper.recentEmployees());
        return body;
    }

    private List<OrganizationDistributionRow> organizationTree() {
        Map<Long, OrgStat> byId = new LinkedHashMap<>();
        List<OrgStat> all = new ArrayList<>();
        for (OrganizationStat row : dashboardMapper.organizationStats()) {
            OrgStat stat = new OrgStat(
                    row.getId(),
                    row.getParentId(),
                    row.getName(),
                    row.getOrgType(),
                    row.getLevelNo(),
                    row.getDirectCount());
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

        List<OrganizationDistributionRow> flattened = new ArrayList<>();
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

    private void flatten(
            OrgStat stat,
            int depth,
            List<OrganizationDistributionRow> result) {
        OrganizationDistributionRow row = new OrganizationDistributionRow(
                stat.id,
                stat.parentId,
                stat.name,
                stat.orgType,
                stat.levelNo,
                depth,
                stat.directCount,
                calculateTotal(stat),
                stat.children.size());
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

        OrgStat(
                Long id,
                Long parentId,
                String name,
                String orgType,
                Integer levelNo,
                Long directCount) {
            this.id = id;
            this.parentId = parentId;
            this.name = name;
            this.orgType = orgType;
            this.levelNo = levelNo;
            this.directCount = directCount == null ? 0L : directCount;
        }
    }
}

