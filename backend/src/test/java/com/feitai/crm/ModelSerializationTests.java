package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Date;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.feitai.crm.model.access.MenuItem;
import com.feitai.crm.model.common.ErrorResponse;
import com.feitai.crm.model.dashboard.RecentEmployee;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class ModelSerializationTests {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    @Test
    void recentEmployeeKeepsLegacyFieldNames() {
        RecentEmployee employee = new RecentEmployee(
                1L,
                "FT001",
                "张三",
                Date.valueOf("2026-01-02"),
                "生产部",
                "操作工");

        JsonNode json = objectMapper.valueToTree(employee);

        assertEquals("FT001", json.get("employee_no").asText());
        assertEquals("张三", json.get("full_name").asText());
        assertEquals("2026-01-02", json.get("hire_date").asText());
        assertEquals("生产部", json.get("org_name").asText());
        assertEquals("操作工", json.get("position_name").asText());
        assertFalse(json.has("employeeNo"));
    }

    @Test
    void menuItemKeepsLegacyFieldNames() {
        MenuItem menu = new MenuItem(
                1L,
                0L,
                "personnel:catalog",
                "人员权限",
                "CATALOG",
                null,
                null,
                null,
                20);

        JsonNode json = objectMapper.valueToTree(menu);

        assertEquals("personnel:catalog", json.get("permission_code").asText());
        assertEquals("人员权限", json.get("permission_name").asText());
        assertEquals("CATALOG", json.get("permission_type").asText());
        assertTrue(json.has("parent_id"));
        assertFalse(json.has("permissionCode"));
    }

    @Test
    void errorResponseOmitsOptionalRequestId() {
        ErrorResponse response = new ErrorResponse(
                "2026-12-19T22:00:00+08:00",
                400,
                "请求参数格式不正确",
                null);

        JsonNode json = objectMapper.valueToTree(response);

        assertEquals(400, json.get("status").asInt());
        assertEquals("请求参数格式不正确", json.get("message").asText());
        assertFalse(json.has("requestId"));
    }
}
