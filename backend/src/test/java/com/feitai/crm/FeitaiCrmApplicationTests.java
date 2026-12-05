package com.feitai.crm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeitaiCrmApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void completePersonnelPermissionFlow() throws Exception {
        String adminToken = login("admin", "Admin@123456");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isArray())
                .andExpect(jsonPath("$.permissions[?(@ == 'employee:view')]").exists());

        JsonNode orgList = read(mockMvc.perform(get("/api/org-units")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        long companyId = findIdByField(orgList, "orgCode", "FEITAI");

        Map<String, Object> orgBody = map(
                "parentId", companyId,
                "orgCode", "QA_" + suffix,
                "orgName", "质量保障部-" + suffix,
                "orgType", "DEPARTMENT",
                "sortNo", 90,
                "status", 1);
        JsonNode org = read(mockMvc.perform(post("/api/org-units")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(orgBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long orgId = org.get("id").asLong();

        Map<String, Object> positionBody = map(
                "positionCode", "QA_" + suffix,
                "positionName", "测试工程师-" + suffix,
                "jobLevel", "P2",
                "sortNo", 90,
                "status", 1);
        JsonNode position = read(mockMvc.perform(post("/api/positions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(positionBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long positionId = position.get("id").asLong();

        String username = "qa_" + suffix;
        Map<String, Object> employeeBody = map(
                "employeeNo", "QA" + suffix,
                "fullName", "测试员工" + suffix,
                "gender", "U",
                "hireDate", "2026-12-05",
                "employmentStatus", "ACTIVE",
                "orgId", orgId,
                "positionId", positionId,
                "accountStatus", 1,
                "username", username,
                "initialPassword", "User@123456");
        JsonNode employee = read(mockMvc.perform(post("/api/employees")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(employeeBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn());
        long userId = employee.get("userId").asLong();

        Map<String, Object> roleBody = map(
                "roleCode", "QA_ROLE_" + suffix,
                "roleName", "测试角色-" + suffix,
                "builtIn", false,
                "status", 1,
                "remark", "自动化测试角色");
        JsonNode role = read(mockMvc.perform(post("/api/roles")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(roleBody)))
                .andExpect(status().isCreated())
                .andReturn());
        long roleId = role.get("id").asLong();

        JsonNode permissionList = read(mockMvc.perform(get("/api/permissions")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        List<Long> permissionIds = new ArrayList<>();
        permissionIds.add(findIdByField(permissionList, "permissionCode", "dashboard:view"));
        permissionIds.add(findIdByField(permissionList, "permissionCode", "employee:view"));

        Map<String, Object> permissionBody = map("ids", permissionIds);
        mockMvc.perform(put("/api/roles/" + roleId + "/permissions")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(permissionBody)))
                .andExpect(status().isNoContent());

        Map<String, Object> grant = map(
                "roleId", roleId,
                "grantOrgId", orgId,
                "dataScopeType", "ORG_TREE",
                "customOrgIds", new ArrayList<>(),
                "status", 1);
        Map<String, Object> grantBody = map("grants", Arrays.asList(grant));
        mockMvc.perform(put("/api/grants/users/" + userId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(grantBody)))
                .andExpect(status().isNoContent());

        JsonNode dashboard = read(mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode organizationTree = dashboard.get("organizationDistributionTree");
        assertEquals("南通飞泰科技", organizationTree.get(0).get("name").asText());
        assertTrue(organizationTree.get(0).get("totalCount").asLong() >= 1);
        JsonNode createdOrg = findNodeById(organizationTree, "id", orgId);
        assertEquals(1, createdOrg.get("directCount").asLong());
        assertEquals(1, createdOrg.get("totalCount").asLong());

        String userToken = login(username, "User@123456");
        mockMvc.perform(get("/api/employees").header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username == '" + username + "')]").exists());

        mockMvc.perform(get("/api/roles").header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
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

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private long findIdByField(JsonNode list, String field, String value) {
        for (JsonNode item : list) {
            if (value.equals(item.path(field).asText())) {
                return item.path("id").asLong();
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private JsonNode findNodeById(JsonNode list, String field, long value) {
        for (JsonNode item : list) {
            if (item.path(field).asLong() == value) {
                return item;
            }
        }
        throw new AssertionError("未找到 " + field + "=" + value);
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}

