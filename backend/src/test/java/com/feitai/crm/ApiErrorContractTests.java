package com.feitai.crm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiErrorContractTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-password}")
    private String adminPassword;

    @BeforeEach
    void enableTestAdmin() {
        jdbc.update(
                "UPDATE sys_user SET password_hash = ?, must_change_password = 0, "
                        + "failed_login_count = 0, locked_until = NULL WHERE username = 'admin'",
                passwordEncoder.encode(adminPassword));
    }

    @Test
    void missingRequiredQueryParameterReturnsBadRequest() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(get("/api/erp/quality/references")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("请求参数格式不正确"));
    }

    @Test
    void missingTraceabilityBatchReturnsBadRequest() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(get("/api/erp/production/traceability")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unknownTraceabilityBatchReturnsNotFound() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(get("/api/erp/production/traceability")
                        .header("Authorization", bearer(token))
                        .param("batchNo", "NO-SUCH-BATCH"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void unknownBomReturnsNotFound() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(get("/api/erp/master/boms/999999999")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String loginAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(Collections.singletonMap(
                                "username", "admin"))))
                .andExpect(status().isBadRequest())
                .andReturn();
        if (result.getResponse().getStatus() != 400) {
            throw new AssertionError("登录参数校验未生效");
        }

        result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(loginBody())))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return body.path("token").asText();
    }

    private java.util.Map<String, Object> loginBody() {
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("username", "admin");
        body.put("password", adminPassword);
        return body;
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
