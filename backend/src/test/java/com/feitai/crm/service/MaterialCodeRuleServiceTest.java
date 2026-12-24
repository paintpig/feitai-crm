package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialCodeResult;
import org.junit.jupiter.api.Test;

class MaterialCodeRuleServiceTest {

    private final MaterialCodeRuleService service = new MaterialCodeRuleService();

    @Test
    void generatesAllOfficialMaterialSamples() {
        assertCode("01-01-01", "01",
                inputs(
                        "voltage", "132.0",
                        "supplierCode", "HX",
                        "foilModel", "100LH06",
                        "widthMm", "6.5"),
                "1132.0HX100LH06065");
        assertCode("01-02-01", "01",
                inputs(
                        "supplierCode", "GY",
                        "foilModel", "50CL04-2",
                        "widthMm", "6.5"),
                "2GY50CL04-2065");
        assertCode("01-03-01", "01",
                inputs(
                        "thicknessUm", "40",
                        "paperModel", "ME260",
                        "widthMm", "8"),
                "340ME260080");
        assertCode("01-04-01", "01",
                inputs(
                        "leadModel", "12083",
                        "formingGrade", "P",
                        "wireDiameterMm", "0.5",
                        "wireLengthMm", "28"),
                "412083P0528");
        assertCode("01-05-01", "01",
                inputs("electrolyteModel", "CP-01"),
                "5CP-01");
        assertCode("01-06-01", "01",
                inputs(
                        "diameterMm", "8",
                        "heightMm", "11.8",
                        "burstCode", "A",
                        "neckCode", "N"),
                "6080118AN");
        assertCode("01-07-01", "01",
                inputs(
                        "rubberMaterial", "R",
                        "rubberAppearance", "P",
                        "diameterMm", "7.3",
                        "thicknessMm", "2.6",
                        "holeDiameterMm", "1.1"),
                "7RP0732611");
        assertCode("01-08-01", "01",
                inputs(
                        "diameterMm", "8",
                        "colorCode", "BL",
                        "sleeveMaterial", "V",
                        "factoryCode", "1",
                        "seriesCode", "RHS",
                        "capacitanceCode", "121",
                        "voltageCode", "2G",
                        "printColorCode", "W"),
                "808BLV1RHS1212GW");
        assertCode("01-09-01", "01",
                inputs(
                        "poleCode", "T",
                        "thicknessMm", "0.2",
                        "widthMm", "5"),
                "9T00205");
        assertCode("01-0A-01", "01",
                inputs(
                        "diameterMm", "35",
                        "thicknessMm", "2.5",
                        "pinHeightMm", "8.3",
                        "pinTypeCode", "02LP"),
                "A0350258302LP");
        assertCode("01-0B-01", "01",
                inputs(
                        "diameterMm", "30",
                        "colorCode", "MB",
                        "thicknessMm", "0.5"),
                "B30MB05");
        assertCode("01-0C-01", "01",
                inputs(
                        "outerDiameterMm", "6",
                        "innerDiameterMm", "3.4",
                        "purity", "99",
                        "thicknessMm", "0.8"),
                "C60349908");
    }

    @Test
    void generatesOfficialProductSample() {
        MaterialCodeResult result = service.generate(
                category("99-01-01", "99"),
                productInputs());

        assertEquals("RHS121M2G18303V1AZCZ30", result.getMaterialCode());
        assertEquals("F", result.getMatFlag());
        assertEquals(Integer.valueOf(2), result.getMaterialKind());
    }

    @Test
    void generatesGenericCodeFromCategoryAndIdentifier() {
        MaterialCategory category = category("02-01-03", "02");
        category.setCategoryName("无水乙醇");

        MaterialCodeResult result = service.generate(
                category,
                inputs("genericIdentifier", "CP01"));

        assertEquals("020103CP01", result.getMaterialCode());
        assertEquals("无水乙醇", result.getMaterialName());
        assertEquals("GENERIC", result.getRuleCode());
    }

    @Test
    void rejectsMissingRequiredRuleInput() {
        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.generate(
                        category("01-01-01", "01"),
                        inputs("voltage", "132.0")));

        assertEquals("请填写供货商别", exception.getMessage());
    }

    private void assertCode(
            String categoryCode,
            String catCode,
            Map<String, String> inputs,
            String expected) {
        MaterialCodeResult result = service.generate(
                category(categoryCode, catCode),
                inputs);
        assertEquals(expected, result.getMaterialCode());
    }

    private MaterialCategory category(String categoryCode, String catCode) {
        MaterialCategory category = new MaterialCategory();
        category.setId(1L);
        category.setCategoryCode(categoryCode);
        category.setCategoryName("测试分类");
        category.setCategoryPath("测试分类");
        category.setCatCode(catCode);
        category.setLevelNo(3);
        category.setStatus(1);
        return category;
    }

    private Map<String, String> productInputs() {
        return inputs(
                "leadType", "R",
                "seriesCode", "HS",
                "capacitanceCode", "121",
                "toleranceCode", "M",
                "voltageCode", "2G",
                "diameterCode", "18",
                "heightCode", "30",
                "sealCode", "3",
                "sleeveCode", "V",
                "brandCode", "1",
                "specialCode", "AZ",
                "formingCode", "CZ",
                "formingSizeCode", "30");
    }

    private Map<String, String> inputs(String... pairs) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            values.put(pairs[index], pairs[index + 1]);
        }
        return values;
    }
}
