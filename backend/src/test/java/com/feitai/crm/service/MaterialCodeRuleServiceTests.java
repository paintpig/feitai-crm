package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialCodeProfile;
import com.feitai.crm.model.master.MaterialCodeResult;
import org.junit.jupiter.api.Test;

class MaterialCodeRuleServiceTests {

    private final MaterialCodeRuleService service = new MaterialCodeRuleService();

    @Test
    void generatesDocumentedMaterialExamples() {
        assertEquals(
                "1132.0HX100LH06065",
                generate(
                        "01-01-01",
                        "voltage", "132.0",
                        "supplierCode", "HX",
                        "foilModel", "100LH06",
                        "widthMm", "6.5"));
        assertEquals(
                "2GY50CL04-2065",
                generate(
                        "01-02-01",
                        "supplierCode", "GY",
                        "foilModel", "50CL04-2",
                        "widthMm", "6.5"));
        assertEquals(
                "340ME260080",
                generate(
                        "01-03-01",
                        "thicknessUm", "40",
                        "paperModel", "ME260",
                        "widthMm", "8"));
        assertEquals(
                "412083P0528",
                generate(
                        "01-04-01",
                        "leadModel", "12083",
                        "formingGrade", "P",
                        "wireDiameterMm", "0.5",
                        "wireLengthMm", "28"));
        assertEquals(
                "5CP-01",
                generate("01-05-01", "electrolyteModel", "CP-01"));
        assertEquals(
                "6080118AN",
                generate(
                        "01-06-01",
                        "diameterMm", "8",
                        "heightMm", "11.8",
                        "burstCode", "A",
                        "neckCode", "N"));
        assertEquals(
                "7RP0732611",
                generate(
                        "01-07-01",
                        "rubberMaterial", "R",
                        "rubberAppearance", "P",
                        "diameterMm", "7.3",
                        "thicknessMm", "2.6",
                        "holeDiameterMm", "1.1"));
        assertEquals(
                "808BLV1RHS1212GW",
                generate(
                        "01-08-01",
                        "diameterMm", "8",
                        "colorCode", "BL",
                        "sleeveMaterial", "V",
                        "factoryCode", "1",
                        "seriesCode", "RHS",
                        "capacitanceCode", "121",
                        "voltageCode", "2G",
                        "printColorCode", "W"));
        assertEquals(
                "9T00205",
                generate(
                        "01-09-01",
                        "poleCode", "T",
                        "thicknessMm", "0.2",
                        "widthMm", "5"));
        assertEquals(
                "A0350258302LP",
                generate(
                        "01-0A-01",
                        "diameterMm", "35",
                        "thicknessMm", "2.5",
                        "pinHeightMm", "8.3",
                        "pinTypeCode", "02LP"));
        assertEquals(
                "B30MB05",
                generate(
                        "01-0B-01",
                        "diameterMm", "30",
                        "colorCode", "MB",
                        "thicknessMm", "0.5"));
        assertEquals(
                "C60349908",
                generate(
                        "01-0C-01",
                        "outerDiameterMm", "6",
                        "innerDiameterMm", "3.4",
                        "purity", "99",
                        "thicknessMm", "0.8"));
    }

    @Test
    void generatesDocumentedTwentyTwoCharacterProductExample() {
        assertEquals(
                "RHS121M2G18303V1AZCZ30",
                generate(
                        "99-01-01",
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
                        "formingSizeCode", "30"));
    }

    @Test
    void generatesFallbackCodeFromCategoryDigitsAndUserIdentifier() {
        MaterialCategory second = category("02-01", "工艺化学品");
        MaterialCodeProfile profile = service.profile(second);
        assertFalse(profile.isOfficialRule());
        assertEquals("0201", profile.getCodePrefix());

        MaterialCodeResult secondResult =
                generate(second, inputs("genericIdentifier", "a001"));
        assertEquals("0201A001", secondResult.getMaterialCode());
        assertEquals("2", secondResult.getMatFlag());
        assertEquals(
                "020101B12",
                generate(category("02-01-01", "氨水"), inputs("genericIdentifier", "B12"))
                        .getMaterialCode());
    }

    @Test
    void rejectsInvalidFallbackIdentifierAndMismatchedProductModel() {
        assertBadRequest(
                () -> generate(category("02-01", "工艺化学品"), inputs(
                        "genericIdentifier", "A_01")));
        assertBadRequest(
                () -> generate(category("02-01", "工艺化学品"), inputs(
                        "genericIdentifier", "A")));
        assertBadRequest(
                () -> generate(category("02-01", "工艺化学品"), inputs(
                        "genericIdentifier", "A-01")));
        assertBadRequest(
                () -> generate(category("02-01", "工艺化学品"), inputs(
                        "genericIdentifier", "12345678901234567890123456789012345678901234567890123456789")));
        assertBadRequest(
                () -> generate(category("99-01-01", "成品"), inputs(
                        "leadType", "R",
                        "seriesCode", "GL",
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
                        "formingSizeCode", "30")));
    }

    @Test
    void rejectsInvalidCodeCharactersAndNonPositiveMeasurements() {
        assertBadRequest(
                () -> generate(
                        "01-01-01",
                        "voltage", "132.0",
                        "supplierCode", "汉X",
                        "foilModel", "100LH06",
                        "widthMm", "6.5"));
        assertBadRequest(
                () -> generate(
                        "01-01-01",
                        "voltage", "132.0",
                        "supplierCode", "HX",
                        "foilModel", "100LH06",
                        "widthMm", "-6.5"));
        assertBadRequest(
                () -> generate(
                        "01-08-01",
                        "diameterMm", "8",
                        "colorCode", "BL",
                        "sleeveMaterial", "V",
                        "factoryCode", "D",
                        "seriesCode", "RHS",
                        "capacitanceCode", "121",
                        "voltageCode", "2G",
                        "printColorCode", "W"));
        assertBadRequest(
                () -> generate("01-05-01", "electrolyteModel", "CP_01"));
    }

    @Test
    void usesDocumentedSealDescriptions() {
        MaterialCodeProfile profile = service.profile(category("99-01-01", "成品"));
        assertEquals(
                "100% 树脂加硫平底（RP）",
                profile.getFields().stream()
                        .filter(field -> "sealCode".equals(field.getKey()))
                        .findFirst()
                        .orElseThrow(AssertionError::new)
                        .getOptions().stream()
                        .filter(option -> "3".equals(option.getValue()))
                        .findFirst()
                        .orElseThrow(AssertionError::new)
                        .getLabel());
        assertEquals(
                "盖板",
                profile.getFields().stream()
                        .filter(field -> "sealCode".equals(field.getKey()))
                        .findFirst()
                        .orElseThrow(AssertionError::new)
                        .getOptions().stream()
                        .filter(option -> "A".equals(option.getValue()))
                        .findFirst()
                        .orElseThrow(AssertionError::new)
                        .getLabel());
    }

    @Test
    void usesSupplierMasterFieldsForFoilCodeSegments() {
        MaterialCodeProfile anode = service.profile(category("01-01-01", "阳极箔"));
        assertTrue(anode.getFields().stream()
                .anyMatch(field -> "supplierCode".equals(field.getKey())
                        && "supplier".equals(field.getType())));
        assertTrue(anode.getSegments().contains("供货商别(2位)"));
    }

    @Test
    void usesControlledHeightAndSpecialCodeValues() {
        MaterialCodeProfile profile = service.profile(category("99-01-01", "成品"));
        assertTrue(profile.getFields().stream()
                .filter(field -> "heightCode".equals(field.getKey()))
                .flatMap(field -> field.getOptions().stream())
                .anyMatch(option -> "06".equals(option.getValue())
                        && "246mm".equals(option.getLabel())));
        assertTrue(profile.getFields().stream()
                .filter(field -> "specialCode".equals(field.getKey()))
                .flatMap(field -> field.getOptions().stream())
                .anyMatch(option -> "1Z".equals(option.getValue())
                        && "不同客户区分料号".equals(option.getLabel())));
    }

    @Test
    void exposesConditionalProductModelOptionsWithoutInventingBlankCodes() {
        MaterialCodeProfile profile = service.profile(category("99-01-01", "成品"));
        assertTrue(profile.isOfficialRule());
        assertEquals("PRODUCT", profile.getRuleCode());
        assertTrue(profile.getFields().stream()
                .anyMatch(field -> "seriesCode".equals(field.getKey())
                        && "leadType".equals(field.getDependsOn())));
        assertTrue(profile.getFields().stream()
                .filter(field -> "formingCode".equals(field.getKey()))
                .flatMap(field -> field.getOptions().stream())
                .noneMatch(option -> "FZ".equals(option.getValue())
                        && option.getLabel().startsWith("成型代码")));
    }

    private String generate(String categoryCode, String... values) {
        return generate(category(categoryCode, "测试分类"), inputs(values)).getMaterialCode();
    }

    private MaterialCodeResult generate(MaterialCategory category, Map<String, String> inputs) {
        return service.generate(category, inputs);
    }

    private MaterialCategory category(String code, String name) {
        MaterialCategory category = new MaterialCategory();
        category.setId(1L);
        category.setCategoryCode(code);
        category.setCatCode(code.substring(0, 2));
        category.setCategoryName(name);
        category.setCategoryPath(name);
        category.setLevelNo(code.length() > 6 ? 3 : code.length() > 2 ? 2 : 1);
        category.setStatus(1);
        return category;
    }

    private Map<String, String> inputs(String... values) {
        Map<String, String> inputs = new LinkedHashMap<>();
        for (int index = 0; index + 1 < values.length; index += 2) {
            inputs.put(values[index], values[index + 1]);
        }
        return inputs;
    }

    private void assertBadRequest(org.junit.jupiter.api.function.Executable executable) {
        ApiException exception = assertThrows(ApiException.class, executable);
        assertEquals(400, exception.getStatus().value());
    }
}
