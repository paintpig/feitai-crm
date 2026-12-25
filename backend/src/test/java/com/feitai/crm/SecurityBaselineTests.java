package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.feitai.crm.service.AuthorizationCacheService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.bootstrap.sample-data-enabled=true")
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class SecurityBaselineTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthorizationCacheService authorizationCache;

    @Value("${app.bootstrap.admin-password}")
    private String bootstrapAdminPassword;

    @BeforeEach
    void resetAdminLoginState() {
        jdbc.update(
                "UPDATE sys_user SET password_hash = ?, must_change_password = 0, " +
                        "failed_login_count = 0, " +
                        "locked_until = NULL WHERE username = 'admin'",
                passwordEncoder.encode(bootstrapAdminPassword));
    }

    @AfterEach
    void restoreAdminLoginState() {
        jdbc.update(
                "UPDATE sys_user SET must_change_password = 1, failed_login_count = 0, " +
                        "locked_until = NULL WHERE username = 'admin'");
    }

    @Test
    void legacyDefaultPasswordIsRejected() throws Exception {
        loginExpectingStatus("admin", legacyDefaultPassword(), 401);
    }

    @Test
    void firstLoginCanOnlyChangePasswordThenOldTokenIsRevoked() throws Exception {
        jdbc.update("UPDATE sys_user SET must_change_password = 1 WHERE username = 'admin'");
        String initialToken = login("admin", bootstrapAdminPassword);

        mockMvc.perform(get("/api/roles")
                        .header("Authorization", bearer(initialToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(initialToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "currentPassword", bootstrapAdminPassword,
                                "newPassword", legacyDefaultPassword()))))
                .andExpect(status().isBadRequest());

        String newPassword = "AdminSecure@2026!";
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(initialToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "currentPassword", bootstrapAdminPassword,
                                "newPassword", newPassword))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", bearer(initialToken)))
                .andExpect(status().isUnauthorized());
        loginExpectingStatus("admin", bootstrapAdminPassword, 401);
        String newToken = login("admin", newPassword);
        mockMvc.perform(get("/api/roles")
                        .header("Authorization", bearer(newToken)))
                .andExpect(status().isOk());
    }

    @Test
    void fiveFailedLoginsLockAccount() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            loginExpectingStatus("admin", "WrongPassword@2026", 401);
        }
        loginExpectingStatus("admin", bootstrapAdminPassword, 423);

        assertEquals(5, jdbc.queryForObject(
                "SELECT failed_login_count FROM sys_user WHERE username = 'admin'",
                Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE username = 'admin' AND locked_until IS NOT NULL",
                Integer.class));
    }

    @Test
    void protectedSuperAdminAndCurrentAccountCannotBeLockedOut() throws Exception {
        String adminToken = loginAdmin();
        JsonNode me = getJson("/api/auth/me", adminToken);
        long currentEmployeeId = me.path("employeeId").asLong();
        long superAdminRoleId = jdbc.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = 'SUPER_ADMIN'",
                Long.class);

        mockMvc.perform(put("/api/roles/" + superAdminRoleId + "/permissions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "ids", new ArrayList<>()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("超级管理员权限由系统保护，不能修改"));

        mockMvc.perform(put("/api/roles/" + superAdminRoleId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "roleCode", "SUPER_ADMIN",
                                "roleName", "超级管理员",
                                "status", 0,
                                "remark", "尝试停用"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("超级管理员角色不能停用"));

        mockMvc.perform(delete("/api/employees/" + currentEmployeeId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能删除当前登录账号"));

        assertEquals(1, jdbc.queryForObject(
                "SELECT status FROM sys_role WHERE id = ?",
                Integer.class,
                superAdminRoleId));
        assertEquals(0, jdbc.queryForObject(
                "SELECT deleted FROM hr_employee WHERE id = ?",
                Integer.class,
                currentEmployeeId));
    }

    @Test
    void nonSuperAdminCannotEscalateRoleOrGrant() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");

        Operator operator = provisionOperator(
                adminToken,
                Arrays.asList("role:view", "role:edit", "grant:view", "grant:edit"),
                adminOrgId,
                "ORG");
        long builtInRoleId = jdbc.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = 'HR_ADMIN'",
                Long.class);
        mockMvc.perform(put("/api/roles/" + builtInRoleId)
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "roleCode", "HR_ADMIN",
                                "roleName", "被篡改的人事角色",
                                "status", 1,
                                "remark", "should fail"))))
                .andExpect(status().isForbidden());

        long targetRoleId = createRole(adminToken, "TARGET_ROLE_" + unique());
        long unownedPermissionId = findPermissionId(
                adminToken, "employee:edit");
        mockMvc.perform(put("/api/roles/" + targetRoleId + "/permissions")
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "ids", Arrays.asList(unownedPermissionId)))))
                .andExpect(status().isForbidden());

        JsonNode targetUser = createEmployee(
                adminToken, adminOrgId, "G" + unique(), true);
        long superAdminRoleId = jdbc.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = 'SUPER_ADMIN'",
                Long.class);
        Map<String, Object> superGrant = map(
                "roleId", superAdminRoleId,
                "grantOrgId", adminOrgId,
                "dataScopeType", "ALL",
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        mockMvc.perform(put("/api/grants/users/" + targetUser.get("userId").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "grants", Arrays.asList(superGrant)))))
                .andExpect(status().isForbidden());

        long delegableRoleId = createRole(adminToken, "DELEGABLE_" + unique());
        List<Long> grantPermissionIds = Arrays.asList(
                findPermissionId(adminToken, "grant:view"),
                findPermissionId(adminToken, "grant:edit"));
        mockMvc.perform(put("/api/roles/" + delegableRoleId + "/permissions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "ids", grantPermissionIds))))
                .andExpect(status().isNoContent());
        Map<String, Object> expandedGrant = map(
                "roleId", delegableRoleId,
                "grantOrgId", adminOrgId,
                "dataScopeType", "ALL",
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        mockMvc.perform(put("/api/grants/users/" + targetUser.get("userId").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "grants", Arrays.asList(expandedGrant)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentScopedEditorCannotCrossOrganization() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        long productionOrgId = findIdByField(organizations, "orgCode", "PROD");

        Operator operator = provisionOperator(
                adminToken,
                Arrays.asList("employee:view", "employee:edit"),
                adminOrgId,
                "ORG");
        JsonNode employees = getJson("/api/employees", adminToken);
        JsonNode bootstrapAdmin = findNodeByField(employees, "employeeNo", "ADMIN001");
        JsonNode outsideEmployee = createEmployee(
                adminToken, productionOrgId, "P" + unique(), false);
        JsonNode insideEmployee = createEmployee(
                adminToken, adminOrgId, "A" + unique(), false);

        Map<String, Object> outsideUpdate = employeeBody(
                outsideEmployee.path("employeeNo").asText(),
                "越权修改-" + unique(),
                productionOrgId);
        mockMvc.perform(put("/api/employees/" + outsideEmployee.get("id").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(outsideUpdate)))
                .andExpect(status().isForbidden());

        Map<String, Object> moveOutside = employeeBody(
                insideEmployee.path("employeeNo").asText(),
                insideEmployee.path("fullName").asText(),
                productionOrgId);
        mockMvc.perform(put("/api/employees/" + insideEmployee.get("id").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(moveOutside)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/employees/" + outsideEmployee.get("id").asLong())
                        .header("Authorization", bearer(operator.token)))
                .andExpect(status().isForbidden());

        Map<String, Object> adminUpdate = employeeBody(
                bootstrapAdmin.path("employeeNo").asText(),
                "被越权修改的管理员",
                adminOrgId);
        mockMvc.perform(put("/api/employees/" + bootstrapAdmin.get("id").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(adminUpdate)))
                .andExpect(status().isForbidden());

        Map<String, Object> allowedUpdate = employeeBody(
                insideEmployee.path("employeeNo").asText(),
                "范围内修改-" + unique(),
                adminOrgId);
        mockMvc.perform(put("/api/employees/" + insideEmployee.get("id").asLong())
                        .header("Authorization", bearer(operator.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(allowedUpdate)))
                .andExpect(status().isOk());
    }

    @Test
    void historicalPasswordCannotBeUsedForNewEmployeeAccount() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        JsonNode employee = createEmployee(
                adminToken, adminOrgId, "H" + unique(), false);
        Map<String, Object> accountBody = map(
                "employeeId", employee.get("id").asLong(),
                "username", "legacy_" + unique(),
                "initialPassword", legacyDefaultPassword(),
                "status", 1);

        mockMvc.perform(post("/api/accounts")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(accountBody)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void builtInRolesProvideUsableDefaults() {
        List<String> hrPermissions = rolePermissions("HR_ADMIN");
        assertTrue(hrPermissions.contains("employee:edit"));
        assertTrue(hrPermissions.contains("organization:edit"));
        assertFalse(hrPermissions.contains("account:edit"));

        List<String> managerPermissions = rolePermissions("DEPT_MANAGER");
        assertTrue(managerPermissions.contains("employee:view"));
        assertTrue(managerPermissions.contains("employee:edit"));
        assertFalse(managerPermissions.contains("organization:edit"));

        List<String> employeePermissions = rolePermissions("EMPLOYEE");
        assertTrue(employeePermissions.contains("profile:view"));
        assertFalse(employeePermissions.contains("employee:view"));

        List<String> superAdminPermissions = rolePermissions("SUPER_ADMIN");
        assertTrue(superAdminPermissions.contains("profile:view"));
        assertTrue(superAdminPermissions.contains("account:edit"));
        assertTrue(superAdminPermissions.contains("purchase:receipt-post"));
        assertTrue(superAdminPermissions.contains("quality:inspection"));

        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_permission WHERE permission_code IN " +
                        "('purchase:edit','sales:edit','production:edit'," +
                        "'warehouse:edit','equipment:edit','quality:edit') " +
                        "AND deleted = 0",
                Integer.class));
    }

    @Test
    void employeeDirectoryIsSeparateFromLoginAccounts() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        JsonNode employee = createEmployee(
                adminToken, adminOrgId, "S" + unique(), false);
        String employeeNo = employee.path("employeeNo").asText();

        mockMvc.perform(get("/api/employees")
                        .header("Authorization", bearer(adminToken))
                        .param("keyword", employeeNo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].employeeNo").value(employeeNo))
                .andExpect(jsonPath("$.items[0].username").doesNotExist());

        String username = "account_" + unique();
        Map<String, Object> accountBody = map(
                "employeeId", employee.get("id").asLong(),
                "username", username,
                "initialPassword", "TempUser@2026!",
                "status", 1);
        JsonNode account = read(mockMvc.perform(post("/api/accounts")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(accountBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn());

        mockMvc.perform(post("/api/accounts")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(accountBody)))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/employees/" + employee.get("id").asLong())
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该员工存在启用中的登录账号，请先在账号管理中停用"));

        mockMvc.perform(put("/api/accounts/" + account.get("id").asLong())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", username,
                                "status", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(0));

        mockMvc.perform(delete("/api/employees/" + employee.get("id").asLong())
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void employeeRoleProvidesSelfProfileButNoBusinessOrDirectoryAccess() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        JsonNode employee = createEmployee(
                adminToken, adminOrgId, "E" + unique(), true);
        long employeeRoleId = jdbc.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = 'EMPLOYEE'",
                Long.class);
        Map<String, Object> grant = map(
                "roleId", employeeRoleId,
                "grantOrgId", adminOrgId,
                "dataScopeType", "SELF",
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        mockMvc.perform(put("/api/grants/users/" + employee.get("userId").asLong())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "grants", Arrays.asList(grant)))))
                .andExpect(status().isNoContent());

        String token = loginAndChangePassword(
                employee.path("username").asText(),
                "TempUser@2026!",
                "SecureUser@2026!");
        mockMvc.perform(get("/api/me/profile")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0].roleCode").value("EMPLOYEE"))
                .andExpect(jsonPath("$.permissions[?(@.permissionCode == 'profile:view')]").exists());
        mockMvc.perform(get("/api/employees")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void forceLogoutAndPasswordResetRevokeAccess() throws Exception {
        String adminToken = loginAdmin();
        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        JsonNode employee = createEmployee(
                adminToken, adminOrgId, "R" + unique(), true);
        String username = employee.path("username").asText();
        long accountId = employee.get("userId").asLong();
        String token = loginAndChangePassword(
                username, "TempUser@2026!", "SecureUser@2026!");

        mockMvc.perform(post("/api/accounts/" + accountId + "/force-logout")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        authorizationCache.invalidateAll();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());

        JsonNode reset = read(mockMvc.perform(post(
                                "/api/accounts/" + accountId + "/reset-password")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        String temporaryPassword = reset.path("temporaryPassword").asText();
        assertTrue(temporaryPassword.length() >= 12);
        authorizationCache.invalidateAll();
        loginExpectingStatus(username, "SecureUser@2026!", 401);

        JsonNode loginResult = read(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", username,
                                "password", temporaryPassword))))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(loginResult.get("user").path("mustChangePassword").asBoolean());
        mockMvc.perform(get("/api/me/profile")
                        .header("Authorization", bearer(loginResult.get("token").asText())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void purchaseReceiptCreationDoesNotGrantPostingPermission() throws Exception {
        String adminToken = loginAdmin();
        JsonNode master = getJson("/api/erp/master", adminToken);
        long materialId = findIdByField(
                master.get("materials"), "materialCode", "1132.0HX100LH06065");
        long supplierId = findIdByField(
                master.get("suppliers"), "supplierCode", "SUP-FT-001");
        long warehouseId = findIdByField(
                master.get("warehouses"), "warehouseCode", "WH-FT-001");

        JsonNode order = read(mockMvc.perform(post("/api/erp/purchase/orders")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "supplierId", supplierId,
                                "orderDate", "2026-12-19",
                                "expectedDate", "2026-12-20",
                                "items", Arrays.asList(map(
                                        "materialId", materialId,
                                        "quantity", 1,
                                        "unitPrice", 1))))))
                .andExpect(status().isCreated())
                .andReturn());

        JsonNode organizations = getJson("/api/org-units", adminToken);
        long adminOrgId = findIdByField(organizations, "orgCode", "ADMIN");
        Operator receiver = provisionOperator(
                adminToken,
                Arrays.asList("purchase:view", "purchase:receipt"),
                adminOrgId,
                "ALL");

        JsonNode receipt = read(mockMvc.perform(post("/api/erp/purchase/receipts")
                        .header("Authorization", bearer(receiver.token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "orderId", order.get("id").asLong(),
                                "warehouseId", warehouseId,
                                "receiptDate", "2026-12-19",
                                "remark", "权限拆分测试"))))
                .andExpect(status().isCreated())
                .andReturn());

        mockMvc.perform(post("/api/erp/purchase/receipts/" + receipt.get("id").asLong() + "/post")
                        .header("Authorization", bearer(receiver.token)))
                .andExpect(status().isForbidden());
    }

    private Operator provisionOperator(
            String adminToken,
            List<String> permissionCodes,
            long grantOrgId,
            String dataScopeType) throws Exception {
        String suffix = unique();
        JsonNode employee = createEmployee(
                adminToken, grantOrgId, "U" + suffix, true);
        long roleId = createRole(adminToken, "OP_ROLE_" + suffix);

        List<Long> permissionIds = new ArrayList<>();
        for (String permissionCode : permissionCodes) {
            permissionIds.add(findPermissionId(adminToken, permissionCode));
        }
        mockMvc.perform(put("/api/roles/" + roleId + "/permissions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map("ids", permissionIds))))
                .andExpect(status().isNoContent());

        Map<String, Object> grant = map(
                "roleId", roleId,
                "grantOrgId", grantOrgId,
                "dataScopeType", dataScopeType,
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        mockMvc.perform(put("/api/grants/users/" + employee.get("userId").asLong())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "grants", Arrays.asList(grant)))))
                .andExpect(status().isNoContent());

        String username = employee.path("username").asText();
        String token = loginAndChangePassword(
                username, "TempUser@2026!", "SecureUser@2026!");
        return new Operator(token);
    }

    private long createRole(String adminToken, String roleCode) throws Exception {
        JsonNode role = read(mockMvc.perform(post("/api/roles")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "roleCode", roleCode,
                                "roleName", "安全测试角色-" + roleCode,
                                "builtIn", false,
                                "status", 1,
                                "remark", "安全基线自动化测试"))))
                .andExpect(status().isCreated())
                .andReturn());
        return role.get("id").asLong();
    }

    private JsonNode createEmployee(
            String adminToken,
            long orgId,
            String prefix,
            boolean withAccount) throws Exception {
        String employeeNo = prefix + unique();
        Map<String, Object> body = employeeBody(
                employeeNo, "安全测试员工-" + employeeNo, orgId);
        ObjectNode employee = (ObjectNode) read(mockMvc.perform(post("/api/employees")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isCreated())
                .andReturn());
        if (withAccount) {
            String username = "user_" + employeeNo.toLowerCase();
            Map<String, Object> accountBody = map(
                    "employeeId", employee.get("id").asLong(),
                    "username", username,
                    "initialPassword", "TempUser@2026!",
                    "status", 1);
            JsonNode account = read(mockMvc.perform(post("/api/accounts")
                            .header("Authorization", bearer(adminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsBytes(accountBody)))
                    .andExpect(status().isCreated())
                    .andReturn());
            employee.put("userId", account.get("id").asLong());
            employee.put("username", username);
        }
        return employee;
    }

    private Map<String, Object> employeeBody(
            String employeeNo,
            String fullName,
            long orgId) {
        return map(
                "employeeNo", employeeNo,
                "fullName", fullName,
                "gender", "U",
                "hireDate", "2026-12-19",
                "employmentStatus", "ACTIVE",
                "orgId", orgId);
    }

    private long findPermissionId(String token, String permissionCode) throws Exception {
        JsonNode permissions = getJson("/api/permissions", token);
        return findIdByField(permissions, "permissionCode", permissionCode);
    }

    private JsonNode getJson(String path, String token) throws Exception {
        return read(mockMvc.perform(get(path)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
    }

    private String loginAdmin() throws Exception {
        return login("admin", bootstrapAdminPassword);
    }

    private String loginAndChangePassword(
            String username,
            String currentPassword,
            String newPassword) throws Exception {
        String initialToken = login(username, currentPassword);
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(initialToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "currentPassword", currentPassword,
                                "newPassword", newPassword))))
                .andExpect(status().isNoContent());
        return login(username, newPassword);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).get("token").asText();
    }

    private void loginExpectingStatus(
            String username,
            String password,
            int expectedStatus) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", username,
                                "password", password))))
                .andExpect(status().is(expectedStatus));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private long findIdByField(JsonNode list, String field, String value) {
        return findNodeByField(list, field, value).path("id").asLong();
    }

    private JsonNode findNodeByField(JsonNode list, String field, String value) {
        JsonNode records = list.isArray() ? list : list.path("items");
        for (JsonNode item : records) {
            if (value.equals(item.path(field).asText())) {
                return item;
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private List<String> rolePermissions(String roleCode) {
        return jdbc.queryForList(
                "SELECT p.permission_code " +
                        "FROM sys_role r " +
                        "JOIN sys_role_permission rp ON rp.role_id = r.id AND rp.deleted = 0 " +
                        "JOIN sys_permission p ON p.id = rp.permission_id " +
                        "AND p.deleted = 0 AND p.status = 1 " +
                        "WHERE r.role_code = ? AND r.deleted = 0",
                String.class,
                roleCode);
    }

    private String legacyDefaultPassword() {
        return new String(new char[]{
                'A', 'd', 'm', 'i', 'n', '@', '1', '2', '3', '4', '5', '6'
        });
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }

    private static final class Operator {
        private final String token;

        private Operator(String token) {
            this.token = token;
        }
    }
}
