package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Collections;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.feitai.crm.model.warehouse.WarehouseCheck;
import com.feitai.crm.model.warehouse.WarehouseCheckUnitTotal;
import com.feitai.crm.model.warehouse.WarehouseTransferItem;
import org.junit.jupiter.api.Test;

class ModelJsonCompatibilityTests {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void transferDetailOmitsInternalInputOnlyFields() throws Exception {
        WarehouseTransferItem item = WarehouseTransferItem.builder()
                .id(1L)
                .materialId(2L)
                .materialCode("MAT-002")
                .quantity(new BigDecimal("3"))
                .unitCost(new BigDecimal("4.5"))
                .build();

        JsonNode json = objectMapper.valueToTree(item);

        assertTrue(json.has("materialCode"));
        assertFalse(json.has("lineNo"));
        assertFalse(json.has("remark"));
    }

    @Test
    void emptyCheckTotalsAreOnlyOmittedWhenThereIsNoDetailData() throws Exception {
        WarehouseCheck summary = new WarehouseCheck();
        assertFalse(objectMapper.valueToTree(summary).has("unitTotals"));

        WarehouseCheck detail = new WarehouseCheck();
        detail.setUnitTotals(Collections.singletonList(new WarehouseCheckUnitTotal()));
        assertTrue(objectMapper.valueToTree(detail).has("unitTotals"));
    }
}
