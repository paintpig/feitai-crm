package com.feitai.crm.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureOrganization("FEITAI", "南通飞泰科技", "COMPANY", 0L);
        long companyId = idOf("SELECT id FROM sys_org_unit WHERE org_code = 'FEITAI' AND deleted = 0");
        ensureOrganization("ADMIN", "综合管理部", "DEPARTMENT", companyId);

        ensurePosition("ADMIN", "系统管理员", "P1");
        ensurePosition("HR", "人事专员", "P2");
        ensurePosition("MANAGER", "部门负责人", "P3");
        ensurePosition("STAFF", "普通员工", "P4");

        ensurePermission("dashboard:view", "工作台", "MENU", "/dashboard", 10);
        ensurePermission("employee:view", "员工档案", "MENU", "/employees", 20);
        ensurePermission("employee:edit", "维护员工", "ACTION", null, 21);
        ensurePermission("organization:view", "组织架构", "MENU", "/organizations", 30);
        ensurePermission("organization:edit", "维护组织", "ACTION", null, 31);
        ensurePermission("position:view", "岗位管理", "MENU", "/positions", 40);
        ensurePermission("position:edit", "维护岗位", "ACTION", null, 41);
        ensurePermission("role:view", "角色管理", "MENU", "/roles", 50);
        ensurePermission("role:edit", "维护角色", "ACTION", null, 51);
        ensurePermission("permission:view", "权限资源", "MENU", "/permissions", 60);
        ensurePermission("permission:edit", "维护权限", "ACTION", null, 61);
        ensurePermission("grant:view", "人员授权", "MENU", "/grants", 70);
        ensurePermission("grant:edit", "分配权限", "ACTION", null, 71);

        ensureRole("SUPER_ADMIN", "超级管理员", "系统内置最高权限角色");
        ensureRole("HR_ADMIN", "人事管理员", "维护员工、组织和岗位");
        ensureRole("DEPT_MANAGER", "部门负责人", "查看并维护本部门员工");
        ensureRole("EMPLOYEE", "普通员工", "查看本人信息");

        long adminRoleId = idOf("SELECT id FROM sys_role WHERE role_code = 'SUPER_ADMIN' AND deleted = 0");
        jdbc.update(
                "INSERT IGNORE INTO sys_role_permission (role_id, permission_id) " +
                        "SELECT ?, id FROM sys_permission WHERE deleted = 0 AND status = 1",
                adminRoleId);

        long adminPositionId = idOf("SELECT id FROM sys_position WHERE position_code = 'ADMIN' AND deleted = 0");
        long adminOrgId = idOf("SELECT id FROM sys_org_unit WHERE org_code = 'ADMIN' AND deleted = 0");
        long adminEmployeeId = ensureAdminEmployee(adminOrgId, adminPositionId);
        long adminUserId = ensureAdminUser(adminEmployeeId);

        Integer grants = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE user_id = ? AND role_id = ? AND deleted = 0",
                Integer.class,
                adminUserId,
                adminRoleId);
        if (grants == null || grants == 0) {
            jdbc.update(
                    "INSERT INTO sys_user_role " +
                            "(user_id, role_id, grant_org_id, data_scope_type, status) " +
                            "VALUES (?, ?, ?, 'ALL', 1)",
                    adminUserId,
                    adminRoleId,
                    companyId);
        }
    }

    private void ensureOrganization(String code, String name, String type, Long parentId) {
        List<Long> existingIds = jdbc.queryForList(
                "SELECT id FROM sys_org_unit WHERE org_code = ? AND deleted = 0",
                Long.class,
                code);
        if (!existingIds.isEmpty()) {
            jdbc.update(
                    "UPDATE sys_org_unit SET org_name = ?, org_type = ? WHERE id = ?",
                    name,
                    type,
                    existingIds.get(0));
            return;
        }
        jdbc.update(
                "INSERT INTO sys_org_unit " +
                        "(parent_id, org_code, org_name, org_type, tree_path, level_no, sort_no, status) " +
                        "VALUES (?, ?, ?, ?, '/', 1, 0, 1)",
                parentId,
                code,
                name,
                type);
        Long id = idOf("SELECT id FROM sys_org_unit WHERE org_code = '" + code + "' AND deleted = 0");
        int level = parentId == 0 ? 1 : jdbc.queryForObject(
                "SELECT level_no + 1 FROM sys_org_unit WHERE id = ?", Integer.class, parentId);
        String prefix = parentId == 0 ? "/" : jdbc.queryForObject(
                "SELECT tree_path FROM sys_org_unit WHERE id = ?", String.class, parentId);
        jdbc.update(
                "UPDATE sys_org_unit SET tree_path = ?, level_no = ? WHERE id = ?",
                prefix + id + "/",
                level,
                id);
    }

    private void ensurePosition(String code, String name, String level) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_position WHERE position_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count != null && count == 0) {
            jdbc.update(
                    "INSERT INTO sys_position (position_code, position_name, job_level, sort_no, status) " +
                            "VALUES (?, ?, ?, 0, 1)",
                    code,
                    name,
                    level);
        }
    }

    private void ensurePermission(
            String code, String name, String type, String routePath, int sort) {
        jdbc.update(
                "INSERT INTO sys_permission " +
                        "(parent_id, permission_code, permission_name, permission_type, route_path, sort_no, visible, status) " +
                        "VALUES (0, ?, ?, ?, ?, ?, 1, 1) " +
                        "ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name), " +
                        "permission_type = VALUES(permission_type), route_path = VALUES(route_path), " +
                        "sort_no = VALUES(sort_no)",
                code,
                name,
                type,
                routePath,
                sort);
    }

    private void ensureRole(String code, String name, String remark) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_role WHERE role_code = ? AND deleted = 0",
                Integer.class,
                code);
        if (count != null && count == 0) {
            jdbc.update(
                    "INSERT INTO sys_role (role_code, role_name, built_in, status, remark) " +
                            "VALUES (?, ?, 1, 1, ?)",
                    code,
                    name,
                    remark);
        }
    }

    private long ensureAdminEmployee(long orgId, long positionId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM hr_employee WHERE employee_no = 'ADMIN001' AND deleted = 0",
                Long.class);
        long employeeId;
        if (ids.isEmpty()) {
            jdbc.update(
                    "INSERT INTO hr_employee " +
                            "(employee_no, full_name, gender, hire_date, employment_status) " +
                            "VALUES ('ADMIN001', '系统管理员', 'U', CURRENT_DATE, 'ACTIVE')");
            employeeId = idOf("SELECT id FROM hr_employee WHERE employee_no = 'ADMIN001' AND deleted = 0");
        } else {
            employeeId = ids.get(0);
        }
        Integer assignmentCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM hr_employee_assignment WHERE employee_id = ? AND primary_flag = 1 AND deleted = 0",
                Integer.class,
                employeeId);
        if (assignmentCount == null || assignmentCount == 0) {
            jdbc.update(
                    "INSERT INTO hr_employee_assignment " +
                            "(employee_id, org_id, position_id, primary_flag, effective_from, status) " +
                            "VALUES (?, ?, ?, 1, CURRENT_DATE, 1)",
                    employeeId,
                    orgId,
                    positionId);
        }
        return employeeId;
    }

    private long ensureAdminUser(long employeeId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0",
                Long.class);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbc.update(
                "INSERT INTO sys_user " +
                        "(employee_id, username, password_hash, account_type, status, must_change_password) " +
                        "VALUES (?, 'admin', ?, 'EMPLOYEE', 1, 1)",
                employeeId,
                passwordEncoder.encode("Admin@123456"));
        return idOf("SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0");
    }

    private long idOf(String sql) {
        Long id = jdbc.queryForObject(sql, Long.class);
        if (id == null) {
            throw new IllegalStateException("初始化数据失败");
        }
        return id;
    }
}

