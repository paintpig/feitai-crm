package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialCodeField;
import com.feitai.crm.model.master.MaterialCodeOption;
import com.feitai.crm.model.master.MaterialCodeProfile;
import com.feitai.crm.model.master.MaterialCodeResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MaterialCodeRuleService {

    public static final String RULE_VERSION = "NTFT-A00-2026.8.6";

    private static final String MATERIAL_SOURCE =
            "NTFT-3-03-048材料料号A00 2026.8.6";
    private static final String PRODUCT_SOURCE =
            "NTFT-3-03-050成品料号A00 2026.8.6";
    private static final Pattern GENERIC_PREFIX = Pattern.compile("^[0-9]{2,6}$");
    private static final Pattern GENERIC_IDENTIFIER =
            Pattern.compile("^[A-Z0-9]{2,16}$");
    private static final Pattern FIXED_CODE = Pattern.compile("^[A-Z0-9]+$");
    private static final Pattern VARIABLE_CODE = Pattern.compile("^[A-Z0-9.-]+$");

    private static final Map<String, String> RULE_BY_SUBCATEGORY = ruleMap();

    public MaterialCodeProfile profile(MaterialCategory category) {
        String ruleCode = ruleCode(category);
        MaterialCodeProfile profile = new MaterialCodeProfile();
        profile.setCategoryId(category.getId());
        profile.setCategoryCode(category.getCategoryCode());
        profile.setCategoryName(category.getCategoryName());
        profile.setCategoryPath(category.getCategoryPath());
        profile.setMaterialKind(materialKind(category));
        profile.setRuleCode(ruleCode);
        profile.setRuleVersion(RULE_VERSION);
        profile.setOfficialRule(!ruleCode.startsWith("GENERIC"));
        profile.setRuleName(ruleName(ruleCode));
        profile.setSegments(segments(ruleCode));
        profile.setFields(fields(ruleCode));
        profile.setExample(example(ruleCode));
        profile.setDescription(description(ruleCode));
        if ("GENERIC".equals(ruleCode)) {
            String prefix = genericPrefix(category);
            profile.setCodePrefix(prefix);
            profile.setSourceDocument("系统通用编码约定");
            profile.setDescription(
                    "无工厂正式料号文件。编码由分类数字码“"
                            + prefix
                            + "”加用户自填标识组成。");
        } else if ("PRODUCT".equals(ruleCode)) {
            profile.setSourceDocument(PRODUCT_SOURCE);
            profile.setDescription("按成品 22 位料号规则生成，保存后不可修改。");
        } else {
            profile.setSourceDocument(MATERIAL_SOURCE);
            profile.setDescription("按材料料号规则生成，保存后不可修改。");
        }
        return profile;
    }

    public MaterialCodeResult generate(
            MaterialCategory category,
            Map<String, String> submittedInputs) {
        String ruleCode = ruleCode(category);
        Map<String, String> inputs = normalizeInputs(submittedInputs);
        String code;
        String matFlag;
        switch (ruleCode) {
            case "FOIL_ANODE":
                code = "1"
                        + voltageCode(inputs, "voltage", "铝箔耐压")
                        + fixed(inputs, "supplierCode", "供货商别", 2)
                        + variableCode(inputs, "foilModel", "箔种名称", 7, 9)
                        + decimalDigits(inputs, "widthMm", "铝箔宽度", 1, 3);
                matFlag = "1";
                break;
            case "FOIL_CATHODE":
                code = "2"
                        + fixed(inputs, "supplierCode", "供应商类别", 2)
                        + variableCode(inputs, "foilModel", "箔种名称", 7, 9)
                        + decimalDigits(inputs, "widthMm", "箔宽度", 1, 3);
                matFlag = "2";
                break;
            case "PAPER":
                code = "3"
                        + integerDigits(inputs, "thicknessUm", "电解纸厚度", 2)
                        + variableCode(inputs, "paperModel", "纸种名称", 4, 6)
                        + decimalDigits(inputs, "widthMm", "电解纸宽度", 1, 3);
                matFlag = "3";
                break;
            case "LEAD":
                code = "4"
                        + fixed(inputs, "leadModel", "导针型号", 5)
                        + oneOf(inputs, "formingGrade", "化成等级",
                                options("F", "高压化成", "P", "普通"))
                        + decimalDigits(inputs, "wireDiameterMm", "CP 线粗细", 1, 2)
                        + integerDigits(inputs, "wireLengthMm", "CP 线长度", 2);
                matFlag = "4";
                break;
            case "ELECTROLYTE":
                code = "5" + variableCode(inputs, "electrolyteModel", "电解液型号", 1, 5);
                matFlag = "5";
                break;
            case "CASE":
                code = "6"
                        + decimalDigits(inputs, "diameterMm", "铝壳直径", 1, 3)
                        + decimalDigits(inputs, "heightMm", "铝壳高度", 1, 3)
                        + oneOf(inputs, "burstCode", "防爆形状",
                                options(
                                        "A", "Y 型",
                                        "B", "十字型",
                                        "N", "无防爆",
                                        "C", "Y 型内防爆涂膜",
                                        "V", "Y 型内防爆不涂膜"))
                        + oneOf(inputs, "neckCode", "颈项状态",
                                options("N", "无颈", "Y", "有颈"));
                matFlag = "6";
                break;
            case "RUBBER":
                code = "7"
                        + oneOf(inputs, "rubberMaterial", "橡胶材质",
                                options(
                                        "R", "100% 丁基胶",
                                        "E", "乙丙胶",
                                        "M", "混合丁基胶"))
                        + oneOf(inputs, "rubberAppearance", "皮头外观",
                                options("P", "平皮头", "T", "台阶皮头"))
                        + decimalDigits(inputs, "diameterMm", "胶塞直径", 1, 3)
                        + decimalDigits(inputs, "thicknessMm", "胶塞厚度", 1, 2)
                        + decimalDigits(inputs, "holeDiameterMm", "孔径", 1, 2);
                matFlag = "7";
                break;
            case "SLEEVE":
                code = "8"
                        + integerDigits(inputs, "diameterMm", "套管直径", 2)
                        + oneOf(inputs, "colorCode", "套管颜色",
                                options(
                                        "BL", "黑色",
                                        "GR", "绿色",
                                        "BR", "棕色",
                                        "PU", "紫色",
                                        "TR", "透明色"))
                        + oneOf(inputs, "sleeveMaterial", "套管材质",
                                options("V", "PVC", "P", "PET"))
                        + oneOf(inputs, "factoryCode", "厂别", factoryOptions())
                        + fixed(inputs, "seriesCode", "引出方式与型号", 3)
                        + productValue(inputs, "capacitanceCode", "标称容量", CAPACITANCE_OPTIONS)
                        + productValue(inputs, "voltageCode", "额定电压", VOLTAGE_OPTIONS)
                        + oneOf(inputs, "printColorCode", "字体颜色",
                                options("W", "白色", "B", "黑色", "G", "金色"));
                matFlag = "8";
                break;
            case "FOIL_STRIP":
                code = "9"
                        + oneOf(inputs, "poleCode", "极性",
                                options("T", "正导箔条", "C", "负导箔条"))
                        + decimalDigits(inputs, "thicknessMm", "导箔条厚度", 1, 3)
                        + integerDigits(inputs, "widthMm", "导箔条宽度", 2);
                matFlag = "9";
                break;
            case "COVER":
                code = "A"
                        + decimalDigits(inputs, "diameterMm", "盖板直径", 1, 4)
                        + decimalDigits(inputs, "thicknessMm", "盖板厚度", 1, 2)
                        + decimalDigits(inputs, "pinHeightMm", "盖板脚高", 1, 2)
                        + fixed(inputs, "pinTypeCode", "盖板脚型", 4);
                matFlag = "A";
                break;
            case "GASKET":
                code = "B"
                        + integerDigits(inputs, "diameterMm", "垫片直径", 2)
                        + fixed(inputs, "colorCode", "垫片颜色", 2)
                        + decimalDigits(inputs, "thicknessMm", "垫片厚度", 1, 2);
                matFlag = "B";
                break;
            case "WASHER":
                code = "C"
                        + decimalDigits(inputs, "outerDiameterMm", "铝华司外径", 1, 2)
                        + decimalDigits(inputs, "innerDiameterMm", "铝华司内径", 1, 2)
                        + integerDigits(inputs, "purity", "纯度", 2)
                        + decimalDigits(inputs, "thicknessMm", "厚度", 1, 2);
                matFlag = "C";
                break;
            case "PRODUCT":
                code = productValue(inputs, "leadType", "引出方式", LEAD_TYPE_OPTIONS)
                        + seriesCode(inputs)
                        + productValue(inputs, "capacitanceCode", "标称容量", CAPACITANCE_OPTIONS)
                        + productValue(inputs, "toleranceCode", "容量偏差", TOLERANCE_OPTIONS)
                        + productValue(inputs, "voltageCode", "额定电压", VOLTAGE_OPTIONS)
                        + productValue(inputs, "diameterCode", "产品直径", DIAMETER_OPTIONS)
                        + productValue(inputs, "heightCode", "产品高度", HEIGHT_OPTIONS)
                        + productValue(inputs, "sealCode", "胶塞", SEAL_OPTIONS)
                        + productValue(inputs, "sleeveCode", "套管", SLEEVE_OPTIONS)
                        + productValue(inputs, "brandCode", "商标", BRAND_OPTIONS)
                        + productValue(inputs, "specialCode", "特殊码", SPECIAL_OPTIONS)
                        + productValue(inputs, "formingCode", "成型方式", FORMING_OPTIONS)
                        + fixed(inputs, "formingSizeCode", "成型尺寸", 2);
                matFlag = "F";
                break;
            default:
                code = genericCode(category, inputs);
                matFlag = genericMatFlag(category);
                break;
        }

        MaterialCodeResult result = new MaterialCodeResult();
        result.setMaterialCode(code);
        result.setMaterialName(category.getCategoryName());
        result.setMatFlag(matFlag);
        result.setMaterialKind(materialKind(category));
        result.setRuleCode(ruleCode);
        result.setRuleVersion(RULE_VERSION);
        result.setRuleInputs(inputs);
        return result;
    }

    public boolean requiresSupplierSelection(MaterialCategory category) {
        String ruleCode = ruleCode(category);
        return "FOIL_ANODE".equals(ruleCode) || "FOIL_CATHODE".equals(ruleCode);
    }

    private Map<String, String> normalizeInputs(Map<String, String> submittedInputs) {
        Map<String, String> inputs = new LinkedHashMap<>();
        if (submittedInputs != null) {
            for (Map.Entry<String, String> entry : submittedInputs.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                inputs.put(entry.getKey(), entry.getValue().trim().toUpperCase(Locale.ROOT));
            }
        }
        return inputs;
    }

    private String genericCode(MaterialCategory category, Map<String, String> inputs) {
        String prefix = genericPrefix(category);
        String identifier = required(inputs, "genericIdentifier", "用户自填标识");
        if (!GENERIC_IDENTIFIER.matcher(identifier).matches()) {
            throw badRequest("用户自填标识必须为 2-16 位大写字母或数字");
        }
        String code = prefix + identifier;
        if (code.length() > 64) {
            throw badRequest("物料编码不能超过 64 位");
        }
        return code;
    }

    private String genericPrefix(MaterialCategory category) {
        String prefix = category.getCategoryCode() == null
                ? ""
                : category.getCategoryCode().replace("-", "");
        if (!GENERIC_PREFIX.matcher(prefix).matches()) {
            throw badRequest("该分类编码不是 2-6 位数字，无法生成通用物料编码");
        }
        return prefix;
    }

    private String genericMatFlag(MaterialCategory category) {
        if (category.getMatFlag() != null && !category.getMatFlag().trim().isEmpty()) {
            return category.getMatFlag().trim().substring(0, 1);
        }
        String categoryCode = category.getCategoryCode();
        if (categoryCode != null && categoryCode.length() >= 2 && categoryCode.charAt(0) == '0') {
            return categoryCode.substring(1, 2);
        }
        return categoryCode == null || categoryCode.isEmpty()
                ? "0"
                : categoryCode.substring(0, 1);
    }

    private String ruleCode(MaterialCategory category) {
        if ("99".equals(category.getCatCode())) {
            return "PRODUCT";
        }
        String subCode = subCode(category.getCategoryCode());
        String ruleCode = RULE_BY_SUBCATEGORY.get(subCode);
        return ruleCode == null ? "GENERIC" : ruleCode;
    }

    private String subCode(String categoryCode) {
        if (categoryCode == null || categoryCode.length() < 5) {
            return "";
        }
        return categoryCode.substring(0, 5);
    }

    private Integer materialKind(MaterialCategory category) {
        return "99".equals(category.getCatCode()) ? Integer.valueOf(2) : Integer.valueOf(1);
    }

    private String ruleName(String ruleCode) {
        switch (ruleCode) {
            case "FOIL_ANODE":
                return "阳极箔料号规则";
            case "FOIL_CATHODE":
                return "阴极箔料号规则";
            case "PAPER":
                return "电解纸料号规则";
            case "LEAD":
                return "引线料号规则";
            case "ELECTROLYTE":
                return "电解液料号规则";
            case "CASE":
                return "铝壳料号规则";
            case "RUBBER":
                return "胶塞料号规则";
            case "SLEEVE":
                return "套管料号规则";
            case "FOIL_STRIP":
                return "导箔条料号规则";
            case "COVER":
                return "盖板料号规则";
            case "GASKET":
                return "垫片料号规则";
            case "WASHER":
                return "铝华司料号规则";
            case "PRODUCT":
                return "成品 22 位料号规则";
            default:
                return "通用分类编码规则";
        }
    }

    private List<String> segments(String ruleCode) {
        switch (ruleCode) {
            case "FOIL_ANODE":
                return Arrays.asList("1", "耐压(5位)", "供货商别(2位)", "箔种(7-9位)", "宽度(3位)");
            case "FOIL_CATHODE":
                return Arrays.asList("2", "供应商类别(2位)", "箔种(7-9位)", "宽度(3位)");
            case "PAPER":
                return Arrays.asList("3", "厚度(2位)", "纸种(4-6位)", "宽度(3位)");
            case "LEAD":
                return Arrays.asList("4", "型号(5位)", "化成(1位)", "线径(2位)", "长度(2位)");
            case "ELECTROLYTE":
                return Arrays.asList("5", "电解液型号(1-5位)");
            case "CASE":
                return Arrays.asList("6", "直径(3位)", "高度(3位)", "防爆(1位)", "颈型(1位)");
            case "RUBBER":
                return Arrays.asList("7", "材质(1位)", "外观(1位)", "直径(3位)", "厚度(2位)", "孔径(2位)");
            case "SLEEVE":
                return Arrays.asList(
                        "8", "直径(2位)", "颜色(2位)", "材质(1位)", "厂别(1位)",
                        "型号(3位)", "容量(3位)", "电压(2位)", "字色(1位)");
            case "FOIL_STRIP":
                return Arrays.asList("9", "极性(1位)", "厚度(3位)", "宽度(2位)");
            case "COVER":
                return Arrays.asList("A", "直径(4位)", "厚度(2位)", "脚高(2位)", "脚型(4位)");
            case "GASKET":
                return Arrays.asList("B", "直径(2位)", "颜色(2位)", "厚度(2位)");
            case "WASHER":
                return Arrays.asList("C", "外径(2位)", "内径(2位)", "纯度(2位)", "厚度(2位)");
            case "PRODUCT":
                return Arrays.asList(
                        "引出(1位)", "型号(2位)", "容量(3位)", "偏差(1位)", "电压(2位)",
                        "直径(2位)", "高度(2位)", "胶塞(1位)", "套管(1位)", "商标(1位)",
                        "特殊码(2位)", "成型方式(2位)", "成型尺寸(2位)");
            default:
                return Arrays.asList("分类数字码(2-6位)", "用户自填标识");
        }
    }

    private String example(String ruleCode) {
        switch (ruleCode) {
            case "FOIL_ANODE":
                return "1132.0HX100LH06065";
            case "FOIL_CATHODE":
                return "2GY50CL04-2065";
            case "PAPER":
                return "340ME260080";
            case "LEAD":
                return "412083P0528";
            case "ELECTROLYTE":
                return "5CP-01";
            case "CASE":
                return "6080118AN";
            case "RUBBER":
                return "7RP0732611";
            case "SLEEVE":
                return "808BLV1RHS1212GW";
            case "FOIL_STRIP":
                return "9T00205";
            case "COVER":
                return "A0350258302LP";
            case "GASKET":
                return "B30MB05";
            case "WASHER":
                return "C60349908";
            case "PRODUCT":
                return "RHS121M2G18303V1AZCZ30";
            default:
                return "分类码 + 自填标识";
        }
    }

    private String description(String ruleCode) {
        if ("GENERIC".equals(ruleCode)) {
            return "";
        }
        return "料号由系统按固定分段生成，物料名称自动采用所选分类名称。";
    }

    private List<MaterialCodeField> fields(String ruleCode) {
        List<MaterialCodeField> fields = new ArrayList<>();
        switch (ruleCode) {
            case "FOIL_ANODE":
                fields.add(number("voltage", "铝箔耐压", "例如 132.0", "编码保留一位小数，共 5 位", "VF"));
                fields.add(supplier(
                        "supplierCode",
                        "供货商别",
                        "请选择供应商档案中的料号供货商别"));
                fields.add(text("foilModel", "箔种名称", "例如 100LH06", "请输入 7-9 位型号代码", 9)
                        .withMinLength(7));
                fields.add(number("widthMm", "铝箔宽度", "例如 6.5", "系统按 0.1mm 精度转换为 3 位", "mm"));
                break;
            case "FOIL_CATHODE":
                fields.add(supplier(
                        "supplierCode",
                        "供应商类别",
                        "请选择供应商档案中的料号供货商别"));
                fields.add(text("foilModel", "箔种名称", "例如 50CL04-2", "请输入 7-9 位型号代码", 9)
                        .withMinLength(7));
                fields.add(number("widthMm", "箔宽度", "例如 6.5", "系统按 0.1mm 精度转换为 3 位", "mm"));
                break;
            case "PAPER":
                fields.add(number("thicknessUm", "电解纸厚度", "例如 40", "整数微米，共 2 位", "μm"));
                fields.add(text("paperModel", "纸种名称", "例如 ME260", "请输入 4-6 位代码", 6)
                        .withMinLength(4));
                fields.add(number("widthMm", "电解纸宽度", "例如 8", "系统按 0.1mm 精度转换为 3 位", "mm"));
                break;
            case "LEAD":
                fields.add(text("leadModel", "导针型号", "例如 12083", "请输入 5 位型号", 5));
                fields.add(select("formingGrade", "化成等级", options("F", "高压化成", "P", "普通")));
                fields.add(number("wireDiameterMm", "CP 线粗细", "例如 0.5", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(number("wireLengthMm", "CP 线长度", "例如 28", "整数毫米，共 2 位", "mm"));
                break;
            case "ELECTROLYTE":
                fields.add(text("electrolyteModel", "电解液型号", "例如 CP-01", "请输入 1-5 位型号", 5)
                        .withMinLength(1));
                break;
            case "CASE":
                fields.add(number("diameterMm", "铝壳直径", "例如 8", "系统按 0.1mm 精度转换为 3 位", "mm"));
                fields.add(number("heightMm", "铝壳高度", "例如 11.8", "系统按 0.1mm 精度转换为 3 位", "mm"));
                fields.add(select("burstCode", "防爆形状",
                        options("A", "Y 型", "B", "十字型", "N", "无防爆",
                                "C", "Y 型内防爆涂膜", "V", "Y 型内防爆不涂膜")));
                fields.add(select("neckCode", "颈项状态", options("N", "无颈", "Y", "有颈")));
                break;
            case "RUBBER":
                fields.add(select("rubberMaterial", "橡胶材质",
                        options("R", "100% 丁基胶", "E", "乙丙胶", "M", "混合丁基胶")));
                fields.add(select("rubberAppearance", "皮头外观",
                        options("P", "平皮头", "T", "台阶皮头")));
                fields.add(number("diameterMm", "橡胶塞直径", "例如 7.3", "系统按 0.1mm 精度转换为 3 位", "mm"));
                fields.add(number("thicknessMm", "橡胶塞厚度", "例如 2.6", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(number("holeDiameterMm", "孔直径", "例如 1.1", "系统按 0.1mm 精度转换为 2 位", "mm"));
                break;
            case "SLEEVE":
                fields.add(number("diameterMm", "套管直径", "例如 8", "整数毫米，共 2 位", "mm"));
                fields.add(select("colorCode", "套管颜色",
                        options("BL", "黑色", "GR", "绿色", "BR", "棕色", "PU", "紫色", "TR", "透明色")));
                fields.add(select("sleeveMaterial", "套管材质", options("V", "PVC", "P", "PET")));
                fields.add(select("factoryCode", "厂别", factoryOptions()));
                fields.add(text("seriesCode", "引出方式与型号", "例如 RHS", "请输入 3 位代码", 3));
                fields.add(select("capacitanceCode", "标称容量", CAPACITANCE_OPTIONS));
                fields.add(select("voltageCode", "额定电压", VOLTAGE_OPTIONS));
                fields.add(select("printColorCode", "字体颜色",
                        options("W", "白色", "B", "黑色", "G", "金色")));
                break;
            case "FOIL_STRIP":
                fields.add(select("poleCode", "极性",
                        options("T", "正导箔条", "C", "负导箔条")));
                fields.add(number("thicknessMm", "导箔条厚度", "例如 0.2", "系统按 0.1mm 精度转换为 3 位", "mm"));
                fields.add(number("widthMm", "导箔条宽度", "例如 5", "整数毫米，共 2 位", "mm"));
                break;
            case "COVER":
                fields.add(number("diameterMm", "盖板直径", "例如 35", "系统按 0.1mm 精度补足 4 位", "mm"));
                fields.add(number("thicknessMm", "盖板厚度", "例如 2.5", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(number("pinHeightMm", "盖板脚高", "例如 8.3", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(text("pinTypeCode", "盖板脚型", "例如 02LP", "请输入 4 位脚型代码", 4));
                break;
            case "GASKET":
                fields.add(number("diameterMm", "垫片直径", "例如 30", "整数毫米，共 2 位", "mm"));
                fields.add(text("colorCode", "垫片颜色", "例如 MB", "请输入 2 位代码", 2));
                fields.add(number("thicknessMm", "垫片厚度", "例如 0.5", "系统按 0.1mm 精度转换为 2 位", "mm"));
                break;
            case "WASHER":
                fields.add(number("outerDiameterMm", "铝华司外径", "例如 6", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(number("innerDiameterMm", "铝华司内径", "例如 3.4", "系统按 0.1mm 精度转换为 2 位", "mm"));
                fields.add(number("purity", "纯度", "例如 99", "整数，共 2 位", "%"));
                fields.add(number("thicknessMm", "铝华司厚度", "例如 0.8", "系统按 0.1mm 精度转换为 2 位", "mm"));
                break;
            case "PRODUCT":
                fields.add(select("leadType", "引出方式", LEAD_TYPE_OPTIONS));
                fields.add(select("seriesCode", "系列型号", SERIES_OPTIONS)
                        .withDependsOn("leadType"));
                fields.add(select("capacitanceCode", "标称容量", CAPACITANCE_OPTIONS));
                fields.add(select("toleranceCode", "容量偏差", TOLERANCE_OPTIONS));
                fields.add(select("voltageCode", "额定电压", VOLTAGE_OPTIONS));
                fields.add(select("diameterCode", "产品直径", DIAMETER_OPTIONS));
                fields.add(select("heightCode", "产品高度", HEIGHT_OPTIONS));
                fields.add(select("sealCode", "胶塞", SEAL_OPTIONS));
                fields.add(select("sleeveCode", "套管", SLEEVE_OPTIONS));
                fields.add(select("brandCode", "商标", BRAND_OPTIONS));
                fields.add(select("specialCode", "特殊码", SPECIAL_OPTIONS));
                fields.add(select("formingCode", "成型方式", FORMING_OPTIONS));
                fields.add(text("formingSizeCode", "成型尺寸", "例如 30", "请输入 2 位成型尺寸代码", 2));
                break;
            default:
                fields.add(text(
                        "genericIdentifier",
                        "用户自填标识",
                        "例如 CP01",
                        "仅允许 2-16 位大写字母或数字",
                        16)
                        .withMinLength(2));
                break;
        }
        return fields;
    }

    private String required(Map<String, String> inputs, String key, String label) {
        String value = inputs.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw badRequest("请填写" + label);
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String fixed(
            Map<String, String> inputs,
            String key,
            String label,
            int length) {
        String value = required(inputs, key, label);
        if (value.length() != length) {
            throw badRequest(label + "必须为 " + length + " 位");
        }
        if (!FIXED_CODE.matcher(value).matches()) {
            throw badRequest(label + "只能包含大写字母和数字");
        }
        return value;
    }

    private String variableCode(
            Map<String, String> inputs,
            String key,
            String label,
            int minLength,
            int maxLength) {
        String value = required(inputs, key, label);
        if (value.length() < minLength || value.length() > maxLength) {
            throw badRequest(label + "必须为 " + minLength + "-" + maxLength + " 位");
        }
        if (!VARIABLE_CODE.matcher(value).matches()) {
            throw badRequest(label + "只能包含大写字母、数字、点和短横线");
        }
        return value;
    }

    private String seriesCode(Map<String, String> inputs) {
        String leadType = productValue(inputs, "leadType", "引出方式", LEAD_TYPE_OPTIONS);
        String series = required(inputs, "seriesCode", "系列型号");
        for (MaterialCodeOption option : SERIES_OPTIONS) {
            if (option.getValue().equals(series)
                    && leadType.equals(option.getParentValue())) {
                return series;
            }
        }
        throw badRequest("系列型号与所选引出方式不匹配");
    }

    private String oneOf(
            Map<String, String> inputs,
            String key,
            String label,
            List<MaterialCodeOption> allowed) {
        String value = required(inputs, key, label);
        for (MaterialCodeOption option : allowed) {
            if (option.getValue().equals(value)) {
                return value;
            }
        }
        throw badRequest(label + "代码不在规则允许范围内");
    }

    private String productValue(
            Map<String, String> inputs,
            String key,
            String label,
            List<MaterialCodeOption> allowed) {
        return oneOf(inputs, key, label, allowed);
    }

    private String voltageCode(Map<String, String> inputs, String key, String label) {
        String raw = required(inputs, key, label);
        try {
            BigDecimal number = new BigDecimal(raw);
            if (number.signum() <= 0) {
                throw badRequest(label + "必须大于 0");
            }
            String value = number
                    .setScale(1, RoundingMode.UNNECESSARY)
                    .toPlainString();
            if (value.length() > 5) {
                throw badRequest(label + "编码超过 5 位");
            }
            while (value.length() < 5) {
                value = "0" + value;
            }
            return value;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw badRequest(label + "必须是最多一位小数的数字");
        }
    }

    private String decimalDigits(
            Map<String, String> inputs,
            String key,
            String label,
            int scale,
            int width) {
        String raw = required(inputs, key, label);
        try {
            BigDecimal number = new BigDecimal(raw);
            if (number.signum() <= 0) {
                throw badRequest(label + "必须大于 0");
            }
            BigDecimal scaled = number
                    .movePointRight(scale)
                    .setScale(0, RoundingMode.UNNECESSARY);
            String value = scaled.toBigInteger().toString();
            if (value.length() > width) {
                throw badRequest(label + "编码超过 " + width + " 位");
            }
            while (value.length() < width) {
                value = "0" + value;
            }
            return value;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw badRequest(label + "精度不符合规则");
        }
    }

    private String integerDigits(
            Map<String, String> inputs,
            String key,
            String label,
            int width) {
        String raw = required(inputs, key, label);
        try {
            BigDecimal number = new BigDecimal(raw);
            if (number.signum() <= 0) {
                throw badRequest(label + "必须大于 0");
            }
            String value = number
                    .setScale(0, RoundingMode.UNNECESSARY)
                    .toBigInteger()
                    .toString();
            if (value.length() > width) {
                throw badRequest(label + "编码超过 " + width + " 位");
            }
            while (value.length() < width) {
                value = "0" + value;
            }
            return value;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw badRequest(label + "必须为整数");
        }
    }

    private ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private MaterialCodeField text(
            String key,
            String label,
            String placeholder,
            String help,
            int maxLength) {
        return new MaterialCodeField(key, label, "text", placeholder, help)
                .withMaxLength(maxLength);
    }

    private MaterialCodeField number(
            String key,
            String label,
            String placeholder,
            String help,
            String unit) {
        return new MaterialCodeField(key, label, "number", placeholder, help)
                .withUnit(unit);
    }

    private MaterialCodeField select(
            String key,
            String label,
            List<MaterialCodeOption> options) {
        return new MaterialCodeField(
                key,
                label,
                "select",
                "请选择",
                "编码值：" + values(options))
                .withOptions(options);
    }

    private MaterialCodeField supplier(
            String key,
            String label,
            String help) {
        return new MaterialCodeField(key, label, "supplier", "请选择供应商", help);
    }

    private String values(List<MaterialCodeOption> options) {
        StringBuilder builder = new StringBuilder();
        for (MaterialCodeOption option : options) {
            if (builder.length() > 0) {
                builder.append(" / ");
            }
            builder.append(option.getValue());
        }
        return builder.toString();
    }

    private static Map<String, String> ruleMap() {
        Map<String, String> rules = new LinkedHashMap<>();
        rules.put("01-01", "FOIL_ANODE");
        rules.put("01-02", "FOIL_CATHODE");
        rules.put("01-03", "PAPER");
        rules.put("01-04", "LEAD");
        rules.put("01-05", "ELECTROLYTE");
        rules.put("01-06", "CASE");
        rules.put("01-07", "RUBBER");
        rules.put("01-08", "SLEEVE");
        rules.put("01-09", "FOIL_STRIP");
        rules.put("01-0A", "COVER");
        rules.put("01-0B", "GASKET");
        rules.put("01-0C", "WASHER");
        return Collections.unmodifiableMap(rules);
    }

    private static List<MaterialCodeOption> options(String... pairs) {
        List<MaterialCodeOption> options = new ArrayList<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            options.add(new MaterialCodeOption(pairs[index], pairs[index + 1]));
        }
        return options;
    }

    private static List<MaterialCodeOption> factoryOptions() {
        return options(
                "1", "FETACON",
                "2", "feitai",
                "3", "NTDNDZ",
                "4", "LH",
                "5", "Sancon",
                "6", "leson",
                "7", "GJ",
                "9", "JF",
                "A", "OMR",
                "B", "MHC",
                "C", "IRO");
    }

    private static List<MaterialCodeOption> dependentOptions(
            String parentValue,
            String... pairs) {
        List<MaterialCodeOption> options = new ArrayList<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            options.add(new MaterialCodeOption(pairs[index], pairs[index + 1], parentValue));
        }
        return options;
    }

    private static List<MaterialCodeOption> seriesOptions() {
        List<MaterialCodeOption> options = new ArrayList<>();
        options.addAll(dependentOptions(
                "R",
                "OH", "CD110", "RH", "CD261", "LH", "CD263", "SH", "CD266",
                "HL", "CD288HL", "KH", "CD286", "GH", "CD287", "RE", "CD117S",
                "ZO", "NP", "MS", "CD11MS", "ME", "CD11ME", "MB", "CD11MB",
                "HS", "CD11HS", "GE", "CD11GES", "GW", "CD11GWS", "GC", "CD11GCS"));
        options.addAll(dependentOptions(
                "L",
                "GL", "CD293", "SL", "CD294", "ML", "CD295", "VE", "CD296",
                "WE", "CD297", "WL", "CD299", "KE", "CDIN", "KL", "CD60",
                "NE", "CD17FX"));
        options.addAll(dependentOptions(
                "G",
                "PT", "CD135", "FT", "CD136", "BK", "CD137", "NP", "CD139",
                "NH", "CD138", "YX", "CD13H"));
        options.addAll(dependentOptions(
                "S",
                "VH", "VH", "VG", "VG", "VC", "VC"));
        return options;
    }

    private static final List<MaterialCodeOption> LEAD_TYPE_OPTIONS = options(
            "R", "引线式",
            "L", "焊针式",
            "G", "螺栓式",
            "S", "贴片式");

    private static final List<MaterialCodeOption> SERIES_OPTIONS = seriesOptions();

    private static final List<MaterialCodeOption> CAPACITANCE_OPTIONS = options(
            "0R1", "0.1μF", "R22", "0.22μF", "R33", "0.33μF", "R47", "0.47μF",
            "10", "1μF", "40", "4μF", "1R5", "1.5μF", "2R2", "2.2μF",
            "1R8", "1.8μF", "2R7", "2.7μF", "3R3", "3.3μF", "4R7", "4.7μF",
            "3R9", "3.9μF", "5R2", "5.2μF", "5R6", "5.6μF", "6R8", "6.8μF",
            "8R2", "8.2μF", "100", "10μF", "120", "12μF", "150", "15μF",
            "180", "18μF", "220", "22μF", "270", "27μF", "330", "33μF",
            "390", "39μF", "470", "47μF", "560", "56μF", "620", "62μF",
            "680", "68μF", "820", "82μF", "101", "100μF", "121", "120μF",
            "151", "150μF", "181", "180μF", "221", "220μF", "271", "270μF",
            "331", "330μF", "471", "470μF", "561", "560μF", "681", "680μF",
            "821", "820μF", "102", "1000μF", "122", "1200μF", "182", "1800μF",
            "222", "2200μF", "272", "2700μF", "332", "3300μF", "472", "4700μF");

    private static final List<MaterialCodeOption> TOLERANCE_OPTIONS = options(
            "A", "-10%～+10%", "B", "-20%～+40%", "C", "-10%～+15%",
            "D", "-20%～+20%", "E", "-10%～+20%", "F", "0%～+20%",
            "G", "-15%～+20%", "H", "-5%～+20%", "I", "-15%～+18%",
            "J", "-23%～+10%", "K", "-10%～+10%", "L", "-15%～+15%",
            "M", "-20%～+20%", "N", "-20%～0%", "O", "-25%～0%",
            "P", "-25%～-15%", "Q", "-20%～-10%", "R", "0%～+20%",
            "S", "-20%～-5%", "T", "+5%～+20%", "U", "-5%～+10%",
            "V", "-10%～+20%", "W", "-50%～0%", "X", "-5%～+20%",
            "Z", "-1%～+4%");

    private static final List<MaterialCodeOption> VOLTAGE_OPTIONS = options(
            "0J", "6.3V", "1A", "10V", "1C", "16V", "1D", "20V",
            "1E", "25V", "1V", "35V", "1G", "40V", "1H", "50V",
            "1M", "82V", "1B", "140V", "1J", "63V", "1K", "80V",
            "2A", "100V", "2B", "120V", "2C", "160V", "2K", "180V",
            "2D", "200V", "2E", "250V", "2J", "300V", "2F", "315V",
            "2U", "330V", "2V", "350V", "2G", "400V", "2X", "420V",
            "2W", "450V", "2H", "500V", "2Y", "550V");

    private static final List<MaterialCodeOption> DIAMETER_OPTIONS = options(
            "03", "3mm", "04", "4mm", "05", "5mm", "06", "6.3mm",
            "08", "8mm", "10", "10mm", "12", "12.5mm", "16", "16mm",
            "18", "18mm", "20", "20mm", "22", "22mm", "25", "25mm",
            "30", "30mm", "35", "35mm", "36", "40mm", "51", "45mm",
            "64", "64mm", "76", "76mm", "90", "90mm", "A1", "101mm");

    private static final List<MaterialCodeOption> HEIGHT_OPTIONS = options(
            "05", "5mm", "09", "9mm", "10", "10mm", "11", "11mm",
            "12", "12mm", "13", "13mm", "14", "14mm", "16", "16mm",
            "18", "18mm", "20", "20mm", "25", "25mm", "30", "30mm",
            "32", "32mm", "36", "36mm", "40", "40mm", "53", "53mm",
            "65", "65mm", "83", "83mm", "96", "96mm", "A4", "104mm",
            "B5", "115mm", "C1", "121mm", "D0", "130mm", "E6", "146mm",
            "F5", "155mm", "G8", "168mm", "H5", "175mm", "I6", "186mm",
            "J5", "195mm", "K6", "206mm", "L9", "219mm", "M0", "220mm",
            "N5", "235mm", "06", "246mm");

    private static final List<MaterialCodeOption> SEAL_OPTIONS = options(
            "1", "EPT 橡胶平底",
            "2", "EPT 橡胶台阶",
            "3", "100% 树脂加硫平底（RP）",
            "4", "100% 树脂加硫台阶（RT）",
            "5", "70% 丁基橡胶平底",
            "6", "70% 丁基橡胶台阶（MT）",
            "A", "盖板");

    private static final List<MaterialCodeOption> SLEEVE_OPTIONS = options(
            "P", "PET 套管", "V", "PVC 套管");

    private static final List<MaterialCodeOption> BRAND_OPTIONS = options(
            "1", "FETACON", "2", "feitai", "3", "NTDNDZ", "4", "LH",
            "5", "Sancon", "6", "leson", "7", "GJ", "9", "JF",
            "A", "OMR", "B", "MHC", "C", "IRO");

    private static final List<MaterialCodeOption> SPECIAL_OPTIONS = options(
            "00", "无特殊码（系统约定）",
            "1Z", "不同客户区分料号",
            "AZ", "CP 线直径 0.5mm",
            "BZ", "CP 线直径 0.6mm",
            "CZ", "CP 线直径 0.8mm",
            "DZ", "CP 线直径 1.0mm",
            "EZ", "加长引线",
            "GZ", "假套",
            "HZ", "-40℃～+125℃",
            "LZ", "-40℃～+130℃",
            "MZ", "限高",
            "PZ", "引线长度 CP 正37/负32mm",
            "RZ", "同客户区分料号",
            "SZ", "-55℃～+105℃",
            "TZ", "低漏电品",
            "VZ", "铝华司",
            "WZ", "导箔条",
            "YZ", "垫片");

    private static final List<MaterialCodeOption> FORMING_OPTIONS = options(
            "AZ", "不成型直切",
            "CZ", "扩脚切左卧",
            "DZ", "扩脚切右卧",
            "EZ", "左卧切脚",
            "FZ", "右卧切脚",
            "GZ", "左 k",
            "HZ", "右 k",
            "IZ", "直角 k",
            "SZ", "直脚",
            "PB", "编带");
}
