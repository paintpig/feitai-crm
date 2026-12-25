package com.feitai.crm;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class MasterDataP0IntegrationTests {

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

    @BeforeEach
    void prepareAdmin() {
        jdbc.update(
                "UPDATE sys_user SET password_hash = ?, must_change_password = 0, "
                        + "failed_login_count = 0, locked_until = NULL WHERE username = 'admin'",
                passwordEncoder.encode(bootstrapAdminPassword));
    }

    @AfterEach
    void restoreAdminPasswordChangeRequirement() {
        jdbc.update(
                "UPDATE sys_user SET must_change_password = 1, failed_login_count = 0, "
                        + "locked_until = NULL WHERE username = 'admin'");
    }

    @Test
    void materialProfileGeneratesCodeAndLocksIdentityOnUpdate() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 4);
        String generatedCode = "5" + suffix.toUpperCase();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        long categoryId = findIdByField(
                master.path("categories"), "categoryCode", "01-05-01");

        mockMvc.perform(get("/api/erp/master/material-code-profiles")
                        .param("categoryId", String.valueOf(categoryId))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleCode").value("ELECTROLYTE"))
                .andExpect(jsonPath("$.officialRule").value(true))
                .andExpect(jsonPath("$.fields[0].key").value("electrolyteModel"));

        mockMvc.perform(post("/api/erp/master/material-code-preview")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "categoryId", categoryId,
                                "ruleInputs", map("electrolyteModel", suffix)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialCode").value(generatedCode))
                .andExpect(jsonPath("$.materialName").value("溶质"))
                .andExpect(jsonPath("$.matFlag").value("5"));
        org.junit.jupiter.api.Assertions.assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM md_material WHERE part_no = ?",
                        Integer.class,
                        generatedCode));

        JsonNode material = read(mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "partNo", "CLIENT-FORGED-CODE",
                                "partName", "客户端伪造名称",
                                "categoryId", categoryId,
                                "unitCode", "PCS",
                                "status", 1,
                                "ruleInputs", map(
                                        "electrolyteModel", suffix)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partNo").value(generatedCode))
                .andExpect(jsonPath("$.partName").value("溶质"))
                .andExpect(jsonPath("$.matFlag").value("5"))
                .andReturn());

        JsonNode ext = objectMapper.readTree(material.path("extJson").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                "ELECTROLYTE",
                ext.path("material_rule_code").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                suffix.toUpperCase(),
                ext.path("material_rule_inputs").path("electrolyteModel").asText());

        mockMvc.perform(put("/api/erp/master/materials/" + material.path("id").asLong())
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "partNo", "TRY-TO-CHANGE",
                                "partName", "非法修改",
                                "categoryId", categoryId,
                                "unitCode", "PCS",
                                "status", 1,
                                "ruleInputs", map("electrolyteModel", suffix)))))
                .andExpect(status().isConflict());
    }

    @Test
    void foilSupplierCodeMustComeFromSupplierMasterAndRemainUnique() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        long anodeCategoryId = findIdByField(
                master.path("categories"), "categoryCode", "01-01-01");
        JsonNode seededSupplier = rowByField(
                master.path("suppliers"), "materialCode", "HX");
        org.junit.jupiter.api.Assertions.assertEquals(
                "HX",
                seededSupplier.path("materialCode").asText());

        mockMvc.perform(get("/api/erp/master/material-code-profiles")
                        .param("categoryId", String.valueOf(anodeCategoryId))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields[1].key").value("supplierCode"))
                .andExpect(jsonPath("$.fields[1].type").value("supplier"));

        mockMvc.perform(post("/api/erp/master/material-code-preview")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "categoryId", anodeCategoryId,
                                "ruleInputs", map(
                                        "voltage", "160.0",
                                        "supplierCode", "ZZ",
                                        "foilModel", "100LH06",
                                        "widthMm", "6.5")))))
                .andExpect(status().isBadRequest());

        String supplierCode = "SUP-TEST-" + suffix.toUpperCase();
        mockMvc.perform(post("/api/erp/master/suppliers")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "supplierCode", supplierCode,
                                "supplierName", "测试料号供应商",
                                "materialCode", "HX",
                                "status", 1))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/erp/master/suppliers")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "supplierCode", supplierCode,
                                "supplierName", "测试料号供应商",
                                "materialCode", "Z9",
                                "status", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.materialCode").value("Z9"));
    }

    @Test
    void inactiveSupplierCanBeCreatedAndReturned() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);

        mockMvc.perform(post("/api/erp/master/suppliers")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "supplierCode", "SUP-INACTIVE-" + suffix.toUpperCase(),
                                "supplierName", "停用测试供应商",
                                "materialCode", "Q7",
                                "status", 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.materialCode").value("Q7"))
                .andExpect(jsonPath("$.status").value(0));
    }

    @Test
    void genericMaterialUsesCategoryPrefixAndLocksRuleInputs() throws Exception {
        String token = loginAdmin();
        String identifier = UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode category = categoryByCode(master.path("categories"), "02-01");
        JsonNode unit = rowByField(master.path("units"), "unitCode", "PCS");
        long categoryId = category.path("id").asLong();
        String expectedCode = "0201" + identifier;

        JsonNode created = read(mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "partNo", "CLIENT-FORGED-GENERIC",
                                "partName", "客户端伪造名称",
                                "categoryId", categoryId,
                                "unitCode", unit.path("unitCode").asText(),
                                "status", 1,
                                "ruleInputs", map("genericIdentifier", identifier)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partNo").value(expectedCode))
                .andExpect(jsonPath("$.partName").value(category.path("categoryName").asText()))
                .andReturn());

        JsonNode ext = objectMapper.readTree(created.path("extJson").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                "GENERIC",
                ext.path("material_rule_code").asText());
        long materialId = created.path("id").asLong();

        Map<String, Object> updateBody = map(
                "categoryId", categoryId,
                "unitCode", unit.path("unitCode").asText(),
                "status", 1,
                "specification", "通用物料更新验证",
                "ruleInputs", map("genericIdentifier", identifier));
        mockMvc.perform(put("/api/erp/master/materials/" + materialId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(updateBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partNo").value(expectedCode))
                .andExpect(jsonPath("$.specification").value("通用物料更新验证"));

        updateBody.put("ruleInputs", map("genericIdentifier", "CHANGED01"));
        mockMvc.perform(put("/api/erp/master/materials/" + materialId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(updateBody)))
                .andExpect(status().isConflict());
    }

    @Test
    void productCustomerPartAndRecipeBomPersistTogether() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        String formingSizeCode = suffix.substring(0, 2).toUpperCase();
        String internalPartNo = "RHS121M2G18303V1AZCZ" + formingSizeCode;
        JsonNode initialMaster = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        long finishedCategoryId = findIdByField(
                initialMaster.path("categories"), "categoryCode", "99-01-01");

        Map<String, String> ruleInputs = new java.util.LinkedHashMap<>();
        ruleInputs.put("leadType", "R");
        ruleInputs.put("seriesCode", "HS");
        ruleInputs.put("capacitanceCode", "121");
        ruleInputs.put("toleranceCode", "M");
        ruleInputs.put("voltageCode", "2G");
        ruleInputs.put("diameterCode", "18");
        ruleInputs.put("heightCode", "30");
        ruleInputs.put("sealCode", "3");
        ruleInputs.put("sleeveCode", "V");
        ruleInputs.put("brandCode", "1");
        ruleInputs.put("specialCode", "AZ");
        ruleInputs.put("formingCode", "CZ");
        ruleInputs.put("formingSizeCode", formingSizeCode);
        Map<String, Object> materialBody = map(
                "materialCode", "IGNORED-CLIENT-CODE",
                "materialName", "客户端名称会被分类覆盖",
                "ruleInputs", ruleInputs,
                "specification", "CD263 16*25",
                "brand", "FETAICON",
                "seriesCode", "LH",
                "productSeries", "CD263",
                "capacitanceCode", "221",
                "nominalCapacitance", new BigDecimal("220"),
                "capacitanceTolerance", "±20%",
                "toleranceCode", "M",
                "voltageCode", "2C",
                "ratedVoltage", new BigDecimal("160"),
                "diameterMm", new BigDecimal("16"),
                "heightMm", new BigDecimal("25"),
                "caseSizeCode", "1625",
                "leadType", "R",
                "formingMethod", "S",
                "formingSize", "Z01",
                "categoryId", finishedCategoryId,
                "materialType", "FINISHED",
                "unitCode", "PCS",
                "standardCost", BigDecimal.ZERO,
                "salePrice", BigDecimal.ZERO,
                "safetyStock", BigDecimal.ZERO,
                "status", 1);
        JsonNode product = read(mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(materialBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.brand").value("FETAICON"))
                .andExpect(jsonPath("$.ratedVoltage").value(160))
                .andExpect(jsonPath("$.partNo").value(internalPartNo))
                .andExpect(jsonPath("$.matFlag").value("F"))
                .andExpect(jsonPath("$.materialKind").value(2))
                .andExpect(jsonPath("$.categoryPath").value("成品 / 引线式电容 / CD11系列引线电容"))
                .andReturn());
        JsonNode parsedPartNo = objectMapper.readTree(product.path("parseJson").asText());
        org.junit.jupiter.api.Assertions.assertEquals("RHS", parsedPartNo.path("part_no").asText().substring(0, 3));
        org.junit.jupiter.api.Assertions.assertEquals(
                "121", parsedPartNo.path("cap_code").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM md_material WHERE part_no = ? AND is_deleted = 0",
                        Integer.class,
                        internalPartNo));
        org.junit.jupiter.api.Assertions.assertEquals(
                "FETAICON",
                objectMapper.readTree(product.path("extJson").asText())
                        .path("brand").asText());

        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        long customerId = master.path("customers").get(0).path("id").asLong();
        List<Long> componentIds = new ArrayList<>();
        for (JsonNode material : master.path("materials")) {
            if (!"FINISHED".equals(material.path("materialType").asText())) {
                componentIds.add(material.path("id").asLong());
            }
            if (componentIds.size() == 2) {
                break;
            }
        }

        mockMvc.perform(post("/api/erp/master/customer-materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "customerId", customerId,
                                "materialId", product.path("id").asLong(),
                                "customerPartNo", "CUS-CAP-" + suffix,
                                "customerProductName", "160V220uF",
                                "customerSpec", "16*25 CD263",
                                "status", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.materialCode").value(internalPartNo));

        List<Map<String, Object>> items = java.util.Arrays.asList(
                map(
                        "materialId", componentIds.get(0),
                        "itemRole", "PAPER_1",
                        "substituteGroup", "PAPER-1",
                        "primaryFlag", true,
                        "materialSpecConstraint", "S40 1.9",
                        "quantity", new BigDecimal("2.5"),
                        "lossRate", new BigDecimal("1.5")),
                map(
                        "materialId", componentIds.get(1),
                        "itemRole", "PAPER_1",
                        "substituteGroup", "PAPER-1",
                        "primaryFlag", false,
                        "materialSpecConstraint", "WD270 1.9",
                        "quantity", new BigDecimal("2.5"),
                        "lossRate", new BigDecimal("1.5")));
        Map<String, Object> bomBody = map(
                "bomCode", "BOM-P0-" + suffix,
                "productId", product.path("id").asLong(),
                "versionNo", "V1.0",
                "status", "ACTIVE",
                "effectiveDate", "2026-12-22",
                "baseOutputQuantity", new BigDecimal("100"),
                "processSpec", "老练 185/170",
                "specialRequirement", "容量 -18%~+20%",
                "items", items);
        JsonNode bom = read(mockMvc.perform(post("/api/erp/master/boms")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(bomBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.baseOutputQuantity").value(100))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].substituteGroup").value("PAPER-1"))
                .andReturn());

        mockMvc.perform(get("/api/erp/master/boms/" + bom.path("id").asLong())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processSpec").value("老练 185/170"))
                .andExpect(jsonPath("$.items[1].primaryFlag").value(false));
    }

    @Test
    void categoryHierarchySupportsThreeLevelCrudAndRejectsFourthLevel() throws Exception {
        String token = loginAdmin();
        String suffix = String.format(
                "%02d",
                70 + Math.floorMod(
                        UUID.randomUUID().toString().hashCode(), 20));

        JsonNode root = createCategory(token, 0L, suffix, "测试一级", 1);
        JsonNode second = createCategory(
                token, root.path("id").asLong(), suffix + "-01", "测试二级", 2);
        JsonNode third = createCategory(
                token, second.path("id").asLong(), suffix + "-01-01", "测试三级", 3);

        org.junit.jupiter.api.Assertions.assertEquals(
                root.path("id").asLong(), second.path("parentId").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(
                second.path("id").asLong(), third.path("parentId").asLong());

        mockMvc.perform(post("/api/erp/master/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "parentId", third.path("id").asLong(),
                                "categoryCode", suffix + "-01-01-01",
                                "categoryName", "不允许的第四级",
                                "status", 1))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/erp/master/categories/" + third.path("id").asLong())
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "parentId", second.path("id").asLong(),
                                "categoryCode", suffix + "-01-01",
                                "categoryName", "测试三级已停用",
                                "status", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("测试三级已停用"))
                .andExpect(jsonPath("$.status").value(0));

        mockMvc.perform(delete("/api/erp/master/categories/" + third.path("id").asLong())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT is_deleted FROM bas_material_thirdcat WHERE third_code = ?",
                        Integer.class,
                        third.path("categoryCode").asText()));
        mockMvc.perform(delete("/api/erp/master/categories/" + second.path("id").asLong())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/erp/master/categories/" + root.path("id").asLong())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    @Test
    void originalThreeLevelSeedAndFullMaterialPathAreAvailable() throws Exception {
        String token = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode categories = master.path("categories");
        JsonNode rawRoot = categoryByCode(categories, "01");
        JsonNode anodeSubcategory = categoryByCode(categories, "01-01");
        JsonNode anodeFoil = categoryByCode(categories, "01-01-01");
        JsonNode capacitor = categoryByCode(categories, "99-01-01");

        org.junit.jupiter.api.Assertions.assertEquals(0, rawRoot.path("parentId").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(
                rawRoot.path("id").asLong(), anodeSubcategory.path("parentId").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(
                anodeSubcategory.path("id").asLong(), anodeFoil.path("parentId").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(3, anodeFoil.path("levelNo").asInt());
        org.junit.jupiter.api.Assertions.assertEquals(
                "主材 / 阳极箔 / 高压阳极箔", anodeFoil.path("categoryPath").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                "成品 / 引线式电容 / CD11系列引线电容",
                capacitor.path("categoryPath").asText());

        JsonNode rawMaterial = null;
        for (JsonNode material : master.path("materials")) {
            if ("1132.0HX100LH06065".equals(material.path("materialCode").asText())) {
                rawMaterial = material;
                break;
            }
        }
        org.junit.jupiter.api.Assertions.assertNotNull(rawMaterial);
        org.junit.jupiter.api.Assertions.assertEquals(
                "主材 / 阳极箔 / 高压阳极箔",
                rawMaterial.path("categoryPath").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM bas_material_thirdcat WHERE third_code = '04-01-99'",
                        Integer.class));
    }

    @Test
    void seedMaterialsExposeStoredSpecificationDetailsForEditing() throws Exception {
        String token = loginAdmin();
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        Map<String, Map<String, String>> expected = new LinkedHashMap<>();
        expected.put("1132.0HX100LH06065", mapOf(
                "voltage", "132.0",
                "supplierCode", "HX",
                "foilModel", "100LH06",
                "widthMm", "6.5"));
        expected.put("2GY50CL04-2065", mapOf(
                "supplierCode", "GY",
                "foilModel", "50CL04-2",
                "widthMm", "6.5"));
        expected.put("5CP-01", mapOf("electrolyteModel", "CP-01"));
        expected.put("6080118AN", mapOf(
                "diameterMm", "8.0",
                "heightMm", "11.8",
                "burstCode", "A",
                "neckCode", "N"));
        expected.put("7RP0732611", mapOf(
                "rubberMaterial", "R",
                "rubberAppearance", "P",
                "diameterMm", "7.3",
                "thicknessMm", "2.6",
                "holeDiameterMm", "1.1"));
        expected.put("RHS121M2G18303V1AZCZ30", mapOf(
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
        expected.put("SP-DJ-001", mapOf("genericIdentifier", "SPDJ001"));
        expected.put("SP-HJ-001", mapOf("genericIdentifier", "SPHJ001"));
        expected.put("SP-LH-001", mapOf("genericIdentifier", "SPLH001"));

        for (Map.Entry<String, Map<String, String>> materialEntry : expected.entrySet()) {
            JsonNode material = rowByField(
                    master.path("materials"),
                    "materialCode",
                    materialEntry.getKey());
            JsonNode ruleInputs = objectMapper
                    .readTree(material.path("extJson").asText())
                    .path("material_rule_inputs");
            JsonNode parsedRuleInputs = objectMapper
                    .readTree(material.path("parseJson").asText())
                    .path("rule_inputs");
            for (Map.Entry<String, String> field : materialEntry.getValue().entrySet()) {
                org.junit.jupiter.api.Assertions.assertEquals(
                        field.getValue(),
                        ruleInputs.path(field.getKey()).asText(),
                        materialEntry.getKey() + "." + field.getKey());
                org.junit.jupiter.api.Assertions.assertEquals(
                        field.getValue(),
                        parsedRuleInputs.path(field.getKey()).asText(),
                        materialEntry.getKey() + ".parseJson." + field.getKey());
            }
        }
    }

    private Map<String, String> mapOf(String... values) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(values[index], values[index + 1]);
        }
        return result;
    }

    @Test
    void secondLevelMaterialCrudStaysInSyncWithCompatibilityTable() throws Exception {
        String token = loginAdmin();
        String modelCode = "Z" + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 4)
                .toUpperCase();
        String materialCode = "5" + modelCode;
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode secondLevel = categoryByCode(master.path("categories"), "01-05");
        JsonNode unit = rowByField(master.path("units"), "unitCode", "PCS");

        Map<String, String> ruleInputs = new LinkedHashMap<>();
        ruleInputs.put("electrolyteModel", modelCode);
        Map<String, Object> body = map(
                "materialCode", "CLIENT-CODE-MUST-BE-IGNORED",
                "materialName", "客户端名称必须被分类覆盖",
                "ruleInputs", ruleInputs,
                "specification", "160V 配方测试",
                "materialKind", 1,
                "materialType", "RAW",
                "categoryId", secondLevel.path("id").asLong(),
                "unitCode", unit.path("unitCode").asText(),
                "unitId", unit.path("id").asLong(),
                "status", 1,
                "extJson", "{\"factory_use\":\"capacitor\"}");
        JsonNode created = read(mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.materialKind").value(1))
                .andExpect(jsonPath("$.partNo").value(materialCode))
                .andExpect(jsonPath("$.materialName").value("电解液"))
                .andExpect(jsonPath("$.categoryPath").value("主材 / 电解液"))
                .andReturn());
        long materialId = created.path("id").asLong();
        org.junit.jupiter.api.Assertions.assertTrue(created.path("thirdCode").isNull());
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM md_material "
                                + "WHERE id = ? AND part_no = ? AND cat_code = '01' "
                                + "AND sub_id = ? AND third_code IS NULL AND is_deleted = 0",
                        Integer.class,
                        materialId,
                        materialCode,
                        secondLevel.path("subId").asLong()));
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM erp_material "
                                + "WHERE id = ? AND material_code = ? AND deleted = 0",
                        Integer.class,
                        materialId,
                        materialCode));

        body.put("materialCode", materialCode);
        body.put("materialName", "电解液");
        body.put("specification", "160V 配方更新");
        mockMvc.perform(put("/api/erp/master/materials/" + materialId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialName").value("电解液"))
                .andExpect(jsonPath("$.categoryId").value(secondLevel.path("id").asLong()));
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM erp_material "
                                + "WHERE id = ? AND material_name = ? AND specification = ?",
                        Integer.class,
                        materialId,
                        "电解液",
                        "160V 配方更新"));

        mockMvc.perform(delete("/api/erp/master/materials/" + materialId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT is_deleted FROM md_material WHERE id = ?",
                        Integer.class,
                        materialId));
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT deleted FROM erp_material WHERE id = ?",
                        Integer.class,
                        materialId));
    }

    @Test
    void materialKindMustMatchFinishedAndNonFinishedCategoryRoots() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        JsonNode master = read(mockMvc.perform(get("/api/erp/master")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn());
        long rawCategoryId =
                categoryByCode(master.path("categories"), "01-05").path("id").asLong();
        long finishedCategoryId =
                categoryByCode(master.path("categories"), "99-01-01").path("id").asLong();
        long unitId = rowByField(master.path("units"), "unitCode", "PCS").path("id").asLong();

        mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "materialCode", "RLH221M2C16251V1CZSZ" + suffix.substring(0, 2),
                                "materialName", "错误分类成品",
                                "materialKind", 2,
                                "materialType", "FINISHED",
                                "categoryId", rawCategoryId,
                                "unitId", unitId,
                                "status", 1))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/erp/master/materials")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "materialCode", "RAW-" + suffix,
                                "materialName", "错误分类原材料",
                                "materialKind", 1,
                                "materialType", "RAW",
                                "categoryId", finishedCategoryId,
                                "unitId", unitId,
                                "status", 1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void equipmentSparePartCreatesSourceMaterialAndCompatibilityRow() throws Exception {
        String token = loginAdmin();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        String partCode = "EQ-SP-" + suffix.toUpperCase();

        mockMvc.perform(post("/api/erp/equipment/spare-parts")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "partCode", partCode,
                                "partName", "测试设备备件",
                                "spareType", "MECHANICAL",
                                "equipmentType", "钉卷机",
                                "specification", "测试规格",
                                "unitCode", "PCS",
                                "safetyStock", new BigDecimal("5"),
                                "referencePrice", new BigDecimal("12.50"),
                                "status", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partCode").value(partCode));

        Long materialId = jdbc.queryForObject(
                "SELECT id FROM md_material WHERE part_no = ? AND is_deleted = 0",
                Long.class,
                partCode);
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM md_material material "
                                + "JOIN bas_material_subcategory sub "
                                + " ON sub.sub_id = material.sub_id "
                                + "WHERE material.id = ? AND material.cat_code = '04' "
                                + "AND sub.sub_code = '04-01' AND material.third_code IS NULL",
                        Integer.class,
                        materialId));
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM erp_material "
                                + "WHERE id = ? AND material_code = ? AND deleted = 0",
                        Integer.class,
                        materialId,
                        partCode));
    }

    private JsonNode createCategory(
            String token, Long parentId, String code, String name, int expectedLevel) throws Exception {
        return read(mockMvc.perform(post("/api/erp/master/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "parentId", parentId,
                                "categoryCode", code,
                                "categoryName", name,
                                "status", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.levelNo").value(expectedLevel))
                .andReturn());
    }

    private String loginAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(map(
                                "username", "admin",
                                "password", bootstrapAdminPassword))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).path("token").asText();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private long findIdByField(JsonNode rows, String field, String value) {
        return categoryByCode(rows, value).path("id").asLong();
    }

    private JsonNode categoryByCode(JsonNode rows, String code) {
        for (JsonNode row : rows) {
            if (code.equals(row.path("categoryCode").asText())) {
                return row;
            }
        }
        throw new AssertionError("Category not found: " + code);
    }

    private JsonNode rowByField(JsonNode rows, String field, String value) {
        for (JsonNode row : rows) {
            if (value.equals(row.path(field).asText())) {
                return row;
            }
        }
        throw new AssertionError("Row not found: " + field + "=" + value);
    }

    private Map<String, Object> map(Object... values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put(String.valueOf(values[index]), values[index + 1]);
        }
        return result;
    }
}
