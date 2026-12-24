package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.bootstrap.sample-data-enabled=true")
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class PaginationApiTests {

    private static final List<String> PAGINATED_ENDPOINTS = Arrays.asList(
            "/api/employees",
            "/api/erp/inventory",
            "/api/erp/inventory/logs",
            "/api/erp/production/work-orders",
            "/api/erp/purchase/requisitions",
            "/api/erp/purchase/orders",
            "/api/erp/purchase/receipts",
            "/api/erp/sales/orders",
            "/api/erp/sales/deliveries",
            "/api/erp/sales/returns",
            "/api/erp/warehouse/balances",
            "/api/erp/warehouse/freezes",
            "/api/erp/warehouse/transfers",
            "/api/erp/warehouse/checks",
            "/api/erp/warehouse/other-io",
            "/api/erp/warehouse/adjustments",
            "/api/erp/equipment/devices",
            "/api/erp/equipment/checks",
            "/api/erp/equipment/downtimes",
            "/api/erp/equipment/maintenances",
            "/api/erp/equipment/spare-parts",
            "/api/erp/equipment/spare-inventory",
            "/api/erp/equipment/spare-inbounds",
            "/api/erp/equipment/spare-issues");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-password}")
    private String bootstrapAdminPassword;

    private String adminToken;

    @BeforeEach
    void logInAsAdmin() throws Exception {
        jdbc.update(
                "UPDATE sys_user SET password_hash = ?, must_change_password = 0, " +
                        "failed_login_count = 0, " +
                        "locked_until = NULL WHERE username = 'admin'",
                passwordEncoder.encode(bootstrapAdminPassword));
        adminToken = loginAdmin();
    }

    @Test
    void everyPaginatedEndpointReturnsTheSharedEnvelope() throws Exception {
        for (String endpoint : PAGINATED_ENDPOINTS) {
            JsonNode page = getPage(endpoint, 1, 1, null);

            assertTrue(page.path("items").isArray(), endpoint + " must return items");
            assertTrue(page.path("total").isIntegralNumber(), endpoint + " must return total");
            assertEquals(1, page.path("page").asInt(), endpoint);
            assertEquals(1, page.path("pageSize").asInt(), endpoint);
            assertTrue(page.path("items").size() <= 1, endpoint + " ignored pageSize");
            assertTrue(
                    page.path("total").asLong() >= page.path("items").size(),
                    endpoint + " returned more items than total");
        }
    }

    @Test
    void invalidPaginationValuesAreNormalizedAndPageSizeIsCapped() throws Exception {
        String noMatch = "NO_MATCH_" + unique();

        JsonNode defaults = getPage("/api/employees", -5, 0, noMatch);
        assertEquals(0, defaults.path("total").asLong());
        assertEquals(0, defaults.path("items").size());
        assertEquals(1, defaults.path("page").asInt());
        assertEquals(20, defaults.path("pageSize").asInt());

        JsonNode capped = getPage("/api/employees", 3, 1000, noMatch);
        assertEquals(0, capped.path("total").asLong());
        assertEquals(0, capped.path("items").size());
        assertEquals(3, capped.path("page").asInt());
        assertEquals(100, capped.path("pageSize").asInt());
    }

    @Test
    void employeePagesHaveStableOrderingWithoutGapsOrDuplicates() throws Exception {
        Long orgId = jdbc.queryForObject(
                "SELECT id FROM sys_org_unit WHERE org_code = 'ADMIN' AND deleted = 0",
                Long.class);
        String prefix = "PAGE-" + unique() + "-";
        List<String> employeeNumbers = Arrays.asList(
                prefix + "01",
                prefix + "02",
                prefix + "03",
                prefix + "04",
                prefix + "05");
        for (String employeeNumber : employeeNumbers) {
            jdbc.update(
                    "INSERT INTO hr_employee " +
                            "(employee_no, full_name, gender, hire_date, employment_status) " +
                            "VALUES (?, ?, 'U', CURRENT_DATE, 'ACTIVE')",
                    employeeNumber,
                    "Pagination " + employeeNumber);
            Long employeeId = jdbc.queryForObject(
                    "SELECT id FROM hr_employee WHERE employee_no = ?",
                    Long.class,
                    employeeNumber);
            jdbc.update(
                    "INSERT INTO hr_employee_assignment " +
                            "(employee_id, org_id, primary_flag, effective_from, status) " +
                            "VALUES (?, ?, 1, CURRENT_DATE, 1)",
                    employeeId,
                    orgId);
        }

        JsonNode first = getPage("/api/employees", 1, 2, prefix);
        JsonNode second = getPage("/api/employees", 2, 2, prefix);
        JsonNode third = getPage("/api/employees", 3, 2, prefix);
        JsonNode beyondEnd = getPage("/api/employees", 4, 2, prefix);

        assertEquals(Arrays.asList(employeeNumbers.get(0), employeeNumbers.get(1)),
                employeeNumbers(first));
        assertEquals(Arrays.asList(employeeNumbers.get(2), employeeNumbers.get(3)),
                employeeNumbers(second));
        assertEquals(Arrays.asList(employeeNumbers.get(4)), employeeNumbers(third));
        assertTrue(employeeNumbers(beyondEnd).isEmpty());

        for (JsonNode page : Arrays.asList(first, second, third, beyondEnd)) {
            assertEquals(5, page.path("total").asLong());
            assertEquals(2, page.path("pageSize").asInt());
        }
        assertEquals(1, first.path("page").asInt());
        assertEquals(2, second.path("page").asInt());
        assertEquals(3, third.path("page").asInt());
        assertEquals(4, beyondEnd.path("page").asInt());
    }

    private JsonNode getPage(
            String endpoint,
            int page,
            int pageSize,
            String keyword) throws Exception {
        MockHttpServletRequestBuilder request = get(endpoint)
                .header("Authorization", bearer(adminToken))
                .param("page", String.valueOf(page))
                .param("pageSize", String.valueOf(pageSize));
        if (keyword != null) {
            request.param("keyword", keyword);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private List<String> employeeNumbers(JsonNode page) {
        List<String> values = new ArrayList<>();
        for (JsonNode employee : page.path("items")) {
            values.add(employee.path("employeeNo").asText());
        }
        return values;
    }

    private String loginAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", "admin",
                                "password", bootstrapAdminPassword))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsByteArray())
                .path("token")
                .asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}
