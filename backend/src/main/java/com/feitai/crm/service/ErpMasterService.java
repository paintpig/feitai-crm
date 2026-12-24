package com.feitai.crm.service;

import java.sql.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ErpMasterMapper;
import com.feitai.crm.model.master.BomDetailView;
import com.feitai.crm.model.master.BomItemView;
import com.feitai.crm.model.master.BomView;
import com.feitai.crm.model.master.CustomerMaterialView;
import com.feitai.crm.model.master.CustomerView;
import com.feitai.crm.model.master.MasterDataOverview;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialCodeProfile;
import com.feitai.crm.model.master.MaterialCodeResult;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.SupplierView;
import com.feitai.crm.model.master.UnitView;
import com.feitai.crm.model.master.WarehouseView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ErpMasterService {

    private static final Pattern BOM_ITEM_ROLE = Pattern.compile("^[A-Z][A-Z0-9_]{0,31}$");
    private static final Pattern MATERIAL_FLAG = Pattern.compile("^[0-9A-C]$");
    private static final Pattern CATEGORY_ROOT = Pattern.compile("^[0-9]{2}$");
    private static final Pattern CATEGORY_SUB = Pattern.compile("^[0-9]{2}-[0-9A-C]{2}$");
    private static final Pattern CATEGORY_THIRD =
            Pattern.compile("^[0-9]{2}-[0-9A-C]{2}-[0-9]{2}$");
    private static final Pattern SUPPLIER_MATERIAL_CODE = Pattern.compile("^[A-Z0-9]{2}$");
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    private final ErpMasterMapper mapper;
    private final MaterialCodeRuleService materialCodeRuleService;

    public ErpMasterService(
            ErpMasterMapper mapper,
            MaterialCodeRuleService materialCodeRuleService) {
        this.mapper = mapper;
        this.materialCodeRuleService = materialCodeRuleService;
    }

    public MasterDataOverview overview() {
        return new MasterDataOverview(
                materials(),
                suppliers(),
                customers(),
                customerMaterials(),
                warehouses(),
                boms(),
                mapper.units(),
                mapper.categories());
    }

    public List<MaterialView> materials() {
        return mapper.materials();
    }

    public List<MaterialCategory> categories() {
        return mapper.categories();
    }

    public MaterialCodeProfile materialCodeProfile(Long categoryId) {
        MaterialCategory category = validateMaterialCategory(categoryId, null, false);
        return materialCodeRuleService.profile(category);
    }

    public MaterialCodeResult previewMaterialCode(
            ErpDtos.MaterialCodePreviewRequest request) {
        MaterialCategory category = validateMaterialCategory(request.categoryId, null, true);
        validateMaterialRuleSupplier(category, request.ruleInputs);
        return materialCodeRuleService.generate(category, request.ruleInputs);
    }

    @Transactional
    public MaterialCategory createCategory(ErpDtos.MaterialCategoryRequest request) {
        normalizeCategory(request);
        validateCategoryParent(request.parentId);
        if (mapper.findCategoryIdByCode(request.categoryCode, null) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "分类编码已存在");
        }
        int levelNo = 1;
        MaterialCategory parent = null;
        if (request.parentId != null && request.parentId > 0) {
            parent = requiredCategory(request.parentId);
            if (parent.getLevelNo() >= 3) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "物料分类最多支持三级");
            }
            if (!Integer.valueOf(1).equals(parent.getStatus())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级分类已停用");
            }
            levelNo = parent.getLevelNo() + 1;
        }
        normalizeCategoryForLevel(request, levelNo, parent);
        mapper.insertCategory(request, levelNo);
        Long id = mapper.findCategoryIdByCode(request.categoryCode, null);
        return requiredCategory(id);
    }

    @Transactional
    public MaterialCategory updateCategory(
            Long id, ErpDtos.MaterialCategoryRequest request) {
        MaterialCategory existing = requiredCategory(id);
        normalizeCategory(request);
        Long owner = mapper.findCategoryIdByCode(request.categoryCode, id);
        if (owner != null) {
            throw new ApiException(HttpStatus.CONFLICT, "分类编码已存在");
        }
        long requestedParentId = request.parentId == null ? 0L : request.parentId;
        long existingParentId = existing.getParentId() == null ? 0L : existing.getParentId();
        if (requestedParentId != existingParentId) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已有分类不允许调整上级分类");
        }
        MaterialCategory parent = existing.getParentId() == null || existing.getParentId() == 0
                ? null
                : requiredCategory(existing.getParentId());
        normalizeCategoryForLevel(request, existing.getLevelNo(), parent);
        if (!existing.getCategoryCode().equals(request.categoryCode)
                && hasCategoryDependencies(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "该分类已有下级分类或物料引用，不能修改编码");
        }
        mapper.updateCategory(id, request, existing.getLevelNo());
        return requiredCategory(id);
    }

    @Transactional
    public void deleteCategory(Long id) {
        MaterialCategory category = requiredCategory(id);
        if (hasCategoryDependencies(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "该分类已有下级分类或物料引用，不能删除");
        }
        mapper.deleteCategory(id, category.getLevelNo());
    }

    @Transactional
    public MaterialView createMaterial(ErpDtos.MaterialRequest request) {
        normalizeMaterial(request, null);
        UnitView unit = validateUnitReferences(request.unitId, request.unitCode);
        request.unitId = unit.getId();
        request.unitCode = unit.getUnitCode();
        MaterialCategory category = validateMaterialCategory(request.categoryId, null, true);
        validateMaterialRuleSupplier(category, request.ruleInputs);
        validateDefaultSupplier(request.supplierCode);
        MaterialCodeResult generated =
                materialCodeRuleService.generate(category, request.ruleInputs);
        request.materialCode = generated.getMaterialCode();
        request.materialName = generated.getMaterialName();
        request.partNo = request.materialCode;
        request.partName = request.materialName;
        request.matFlag = generated.getMatFlag();
        request.materialKind = generated.getMaterialKind();
        request.materialType = materialType(request.materialKind);
        request.ruleInputs = generated.getRuleInputs();
        request.resolvedRuleCode = generated.getRuleCode();
        request.resolvedRuleVersion = generated.getRuleVersion();
        applyMaterialCategory(request, category);
        rebuildMaterialJson(request);
        if (mapper.findMaterialIdByCode(request.materialCode) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "物料编码已存在");
        }
        mapper.insertMaterial(request);
        Long id = idOf(mapper.findMaterialIdByCode(request.materialCode));
        mapper.syncMaterialCompatibility(id);
        return material(id);
    }

    @Transactional
    public MaterialView updateMaterial(Long id, ErpDtos.MaterialRequest request) {
        MaterialView existing = material(id);
        validateImmutableMaterialIdentity(request, existing);
        request.materialCode = existing.getMaterialCode();
        request.materialName = existing.getMaterialName();
        request.partNo = existing.getMaterialCode();
        request.partName = existing.getMaterialName();
        request.categoryId = existing.getCategoryId();
        request.matFlag = existing.getMatFlag();
        request.materialKind = existing.getMaterialKind();
        request.materialType = existing.getMaterialType();
        if (!StringUtils.hasText(request.extJson)) {
            request.extJson = existing.getExtJson();
        }
        applyExistingRuleMetadata(request, existing);
        normalizeMaterial(request, existing);
        UnitView unit = validateUnitReferences(request.unitId, request.unitCode);
        request.unitId = unit.getId();
        request.unitCode = unit.getUnitCode();
        MaterialCategory category =
                validateMaterialCategory(request.categoryId, request.materialKind, false);
        validateDefaultSupplier(request.supplierCode);
        applyMaterialCategory(request, category);
        request.materialCode = existing.getMaterialCode();
        request.materialName = existing.getMaterialName();
        request.partNo = existing.getMaterialCode();
        request.partName = existing.getMaterialName();
        request.matFlag = existing.getMatFlag();
        rebuildMaterialJson(request);
        Long codeOwner = mapper.findMaterialIdByCode(request.materialCode);
        if (codeOwner != null && !codeOwner.equals(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "物料编码已存在");
        }
        mapper.updateMaterial(id, request);
        mapper.syncMaterialCompatibility(id);
        return material(id);
    }

    @Transactional
    public void deleteMaterial(Long id) {
        require(mapper.findMaterialId(id), "物料不存在");
        Integer used = mapper.materialUsageCount(id);
        if (used != null && used > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "物料已有BOM或库存，不能删除，可改为停用");
        }
        mapper.deleteMaterial(id);
        mapper.syncMaterialCompatibility(id);
    }

    public List<SupplierView> suppliers() {
        return mapper.suppliers();
    }

    public SupplierView createSupplier(ErpDtos.SupplierRequest request) {
        normalizeSupplier(request, null);
        mapper.insertSupplier(
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.materialCode,
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark);
        return supplier(idOf(mapper.findSupplierIdByCode(request.supplierCode.trim())));
    }

    public SupplierView updateSupplier(Long id, ErpDtos.SupplierRequest request) {
        require(mapper.findSupplierId(id), "供应商不存在");
        normalizeSupplier(request, id);
        mapper.updateSupplier(
                id,
                request.supplierCode.trim(),
                request.supplierName.trim(),
                request.materialCode,
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                request.status == null ? 1 : request.status,
                request.remark);
        return supplier(id);
    }

    public void deleteSupplier(Long id) {
        require(mapper.findSupplierId(id), "供应商不存在");
        mapper.deleteSupplier(id);
    }

    public List<CustomerView> customers() {
        return mapper.customers();
    }

    public CustomerView createCustomer(ErpDtos.CustomerRequest request) {
        mapper.insertCustomer(
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark);
        return customer(idOf(mapper.findCustomerIdByCode(request.customerCode.trim())));
    }

    public CustomerView updateCustomer(Long id, ErpDtos.CustomerRequest request) {
        require(mapper.findCustomerId(id), "客户不存在");
        mapper.updateCustomer(
                id,
                request.customerCode.trim(),
                request.customerName.trim(),
                request.contactName,
                request.mobile,
                request.email,
                request.address,
                ErpSupport.decimal(request.creditLimit),
                request.status == null ? 1 : request.status,
                request.remark);
        return customer(id);
    }

    public void deleteCustomer(Long id) {
        require(mapper.findCustomerId(id), "客户不存在");
        mapper.deleteCustomer(id);
    }

    public List<CustomerMaterialView> customerMaterials() {
        return mapper.customerMaterials();
    }

    @Transactional
    public CustomerMaterialView createCustomerMaterial(ErpDtos.CustomerMaterialRequest request) {
        normalizeCustomerMaterial(request);
        validateCustomerMaterialReferences(request);
        if (mapper.findCustomerMaterialIdByPartNo(
                request.customerId, request.customerPartNo) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "该客户料号已映射内部产品");
        }
        mapper.insertCustomerMaterial(request);
        Long id = idOf(mapper.findCustomerMaterialIdByPartNo(
                request.customerId, request.customerPartNo));
        return customerMaterial(id);
    }

    @Transactional
    public CustomerMaterialView updateCustomerMaterial(
            Long id,
            ErpDtos.CustomerMaterialRequest request) {
        require(mapper.findCustomerMaterialId(id), "客户料号映射不存在");
        normalizeCustomerMaterial(request);
        validateCustomerMaterialReferences(request);
        Long owner = mapper.findCustomerMaterialIdByPartNo(
                request.customerId, request.customerPartNo);
        if (owner != null && !owner.equals(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "该客户料号已映射内部产品");
        }
        mapper.updateCustomerMaterial(id, request);
        return customerMaterial(id);
    }

    public void deleteCustomerMaterial(Long id) {
        require(mapper.findCustomerMaterialId(id), "客户料号映射不存在");
        mapper.deleteCustomerMaterial(id);
    }

    public List<WarehouseView> warehouses() {
        return mapper.warehouses();
    }

    public WarehouseView createWarehouse(ErpDtos.WarehouseRequest request) {
        validateWarehouseAttributes(request);
        mapper.insertWarehouse(request);
        return warehouse(idOf(mapper.findWarehouseIdByCode(request.warehouseCode.trim())));
    }

    public WarehouseView updateWarehouse(Long id, ErpDtos.WarehouseRequest request) {
        require(mapper.findWarehouseId(id), "仓库不存在");
        validateWarehouseAttributes(request);
        mapper.updateWarehouse(id, request);
        return warehouse(id);
    }

    private void validateWarehouseAttributes(ErpDtos.WarehouseRequest request) {
        if (request.temperatureMin != null
                && request.temperatureMax != null
                && request.temperatureMin.compareTo(request.temperatureMax) > 0) {
            throw new com.feitai.crm.common.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "仓库温度下限不能高于上限");
        }
        if (request.humidityMin != null
                && request.humidityMax != null
                && request.humidityMin.compareTo(request.humidityMax) > 0) {
            throw new com.feitai.crm.common.ApiException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "仓库湿度下限不能高于上限");
        }
    }

    public void deleteWarehouse(Long id) {
        require(mapper.findWarehouseId(id), "仓库不存在");
        Integer stock = mapper.warehouseStockCount(id);
        if (stock != null && stock > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "仓库仍有库存，不能删除");
        }
        mapper.deleteWarehouse(id);
    }

    public List<BomView> boms() {
        return mapper.boms();
    }

    public BomDetailView bom(Long id) {
        List<BomView> rows = mapper.bomHeader(id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOM不存在");
        }
        BomView header = rows.get(0);
        List<BomItemView> items = mapper.bomItems(id);
        return new BomDetailView(
                header.getId(),
                header.getBomCode(),
                header.getProductId(),
                header.getProductCode(),
                header.getProductName(),
                header.getVersionNo(),
                header.getStatus(),
                header.getEffectiveDate(),
                header.getBaseOutputQuantity(),
                header.getProcessSpec(),
                header.getSpecialRequirement(),
                header.getRemark(),
                items);
    }

    @Transactional
    public BomDetailView createBom(ErpDtos.BomRequest request) {
        normalizeBom(request);
        validateBom(request);
        mapper.insertBom(
                request.bomCode,
                request.productId,
                request.versionNo,
                request.status,
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : new Date(System.currentTimeMillis()),
                request.baseOutputQuantity,
                request.processSpec,
                request.specialRequirement,
                request.remark);
        Long id = idOf(mapper.findBomIdByCode(request.bomCode));
        insertBomItems(id, request);
        return bom(id);
    }

    @Transactional
    public BomDetailView updateBom(Long id, ErpDtos.BomRequest request) {
        require(mapper.findBomId(id), "BOM不存在");
        normalizeBom(request);
        validateBom(request);
        mapper.updateBom(
                id,
                request.bomCode,
                request.productId,
                request.versionNo,
                request.status,
                StringUtils.hasText(request.effectiveDate)
                        ? ErpSupport.parseDate(request.effectiveDate)
                        : null,
                request.baseOutputQuantity,
                request.processSpec,
                request.specialRequirement,
                request.remark);
        mapper.deleteBomItems(id);
        insertBomItems(id, request);
        return bom(id);
    }

    public void deleteBom(Long id) {
        require(mapper.findBomId(id), "BOM不存在");
        mapper.deleteBom(id);
    }

    public Long defaultWarehouseId() {
        Long id = mapper.defaultWarehouseId();
        if (id == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请先建立启用状态的仓库");
        }
        return id;
    }

    public Long findActiveBom(Long productId) {
        Long id = mapper.activeBomId(productId);
        if (id == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "该产品没有启用中的BOM");
        }
        return id;
    }

    private UnitView validateUnitReferences(Long unitId, String unitCode) {
        UnitView unit = null;
        if (unitId != null && unitId > 0) {
            unit = mapper.findActiveUnitById(unitId);
        } else if (StringUtils.hasText(unitCode)) {
            unit = mapper.findActiveUnitByCode(unitCode.trim().toUpperCase(Locale.ROOT));
        }
        if (unit == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "计量单位不存在或已停用");
        }
        if (StringUtils.hasText(unitCode)
                && !unit.getUnitCode().equalsIgnoreCase(unitCode.trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "计量单位ID与单位编码不一致");
        }
        return unit;
    }

    private MaterialCategory validateMaterialCategory(
            Long categoryId,
            Integer materialKind,
            boolean requireActive) {
        if (categoryId == null || categoryId <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择物料分类");
        }
        MaterialCategory category = requiredCategory(categoryId);
        if (category.getLevelNo() == null || category.getLevelNo() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料必须选择二级或三级分类");
        }
        if (requireActive && !Integer.valueOf(1).equals(category.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料必须选择启用的二级或三级分类");
        }
        boolean finishedCategory = "99".equals(category.getCatCode());
        if (materialKind != null
                && Integer.valueOf(2).equals(materialKind)
                && !finishedCategory) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "成品只能选择99成品根分类下的物料分类");
        }
        if (materialKind != null
                && !Integer.valueOf(2).equals(materialKind)
                && finishedCategory) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "原材料和半成品不能选择99成品根分类");
        }
        return category;
    }

    private void validateImmutableMaterialIdentity(
            ErpDtos.MaterialRequest request,
            MaterialView existing) {
        if (request.categoryId != null
                && !request.categoryId.equals(existing.getCategoryId())) {
            throw new ApiException(HttpStatus.CONFLICT, "物料创建后不能修改分类");
        }
        String submittedCode = StringUtils.hasText(request.materialCode)
                ? request.materialCode
                : request.partNo;
        if (StringUtils.hasText(submittedCode)
                && !submittedCode.trim().equalsIgnoreCase(existing.getMaterialCode())) {
            throw new ApiException(HttpStatus.CONFLICT, "物料编码创建后不能修改");
        }
        String submittedName = StringUtils.hasText(request.materialName)
                ? request.materialName
                : request.partName;
        if (StringUtils.hasText(submittedName)
                && !submittedName.trim().equals(existing.getMaterialName())) {
            throw new ApiException(HttpStatus.CONFLICT, "物料名称由分类自动生成，不能修改");
        }
        if (StringUtils.hasText(request.matFlag)
                && !request.matFlag.trim().equalsIgnoreCase(existing.getMatFlag())) {
            throw new ApiException(HttpStatus.CONFLICT, "物料标识由编码规则生成，不能修改");
        }

        Map<String, String> existingInputs = readRuleInputs(existing.getExtJson());
        Map<String, String> submittedInputs = normalizeRuleInputs(request.ruleInputs);
        if (!existingInputs.isEmpty()
                && !submittedInputs.isEmpty()
                && !existingInputs.equals(submittedInputs)) {
            throw new ApiException(HttpStatus.CONFLICT, "物料编码规则信息创建后不能修改");
        }
    }

    private void applyExistingRuleMetadata(
            ErpDtos.MaterialRequest request,
            MaterialView existing) {
        ObjectNode ext = parseMaterialExt(existing.getExtJson());
        request.resolvedRuleCode = textValue(ext, "material_rule_code");
        request.resolvedRuleVersion = textValue(ext, "material_rule_version");
        request.ruleInputs = readRuleInputs(existing.getExtJson());
        request.parseJson = existing.getParseJson();
    }

    private ObjectNode parseMaterialExt(String extJson) {
        if (!StringUtils.hasText(extJson)) {
            return JSON_MAPPER.createObjectNode();
        }
        try {
            JsonNode parsed = JSON_MAPPER.readTree(extJson);
            if (parsed == null || !parsed.isObject()) {
                return JSON_MAPPER.createObjectNode();
            }
            return ((ObjectNode) parsed).deepCopy();
        } catch (JsonProcessingException exception) {
            return JSON_MAPPER.createObjectNode();
        }
    }

    private Map<String, String> readRuleInputs(String extJson) {
        Map<String, String> inputs = new HashMap<>();
        JsonNode ruleInputs = parseMaterialExt(extJson).path("material_rule_inputs");
        if (!ruleInputs.isObject()) {
            return inputs;
        }
        java.util.Iterator<Map.Entry<String, JsonNode>> fields = ruleInputs.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            if (!field.getValue().isNull()) {
                inputs.put(field.getKey(), field.getValue().asText().trim().toUpperCase(Locale.ROOT));
            }
        }
        return inputs;
    }

    private Map<String, String> normalizeRuleInputs(Map<String, String> submitted) {
        Map<String, String> inputs = new HashMap<>();
        if (submitted == null) {
            return inputs;
        }
        for (Map.Entry<String, String> entry : submitted.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                inputs.put(entry.getKey(), entry.getValue().trim().toUpperCase(Locale.ROOT));
            }
        }
        return inputs;
    }

    private String textValue(ObjectNode node, String key) {
        JsonNode value = node.get(key);
        return value == null || value.isNull() ? null : value.asText();
    }

    private MaterialCategory requiredCategory(Long id) {
        MaterialCategory category = id == null ? null : mapper.findCategory(id);
        if (category == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "物料分类不存在");
        }
        return category;
    }

    private void validateCategoryParent(Long parentId) {
        if (parentId != null && parentId < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "上级分类不正确");
        }
    }

    private boolean hasCategoryDependencies(Long id) {
        Integer children = mapper.categoryChildCount(id);
        Integer materials = mapper.categoryMaterialCount(id);
        return (children != null && children > 0) || (materials != null && materials > 0);
    }

    private void normalizeCategory(ErpDtos.MaterialCategoryRequest request) {
        if (request == null || !StringUtils.hasText(request.categoryCode)
                || !StringUtils.hasText(request.categoryName)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "分类编码和分类名称不能为空");
        }
        request.categoryCode = request.categoryCode.trim().toUpperCase(Locale.ROOT);
        request.categoryName = request.categoryName.trim();
        request.parentId = request.parentId == null ? 0L : request.parentId;
        request.defaultWarehouseZone = trimToNull(request.defaultWarehouseZone);
        request.matFlag = trimToNull(request.matFlag);
        if (request.matFlag != null) {
            request.matFlag = request.matFlag.toUpperCase(Locale.ROOT);
        }
        request.sortNo = request.sortNo == null ? 0 : request.sortNo;
        request.status = request.status == null ? 1 : request.status;
        if (request.status != 0 && request.status != 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "分类状态不正确");
        }
        request.remark = trimToNull(request.remark);
    }

    private void validateCategoryCode(String categoryCode, Integer levelNo) {
        Pattern pattern = levelNo == null || levelNo <= 1
                ? CATEGORY_ROOT
                : levelNo == 2 ? CATEGORY_SUB : CATEGORY_THIRD;
        if (categoryCode == null || !pattern.matcher(categoryCode).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "分类编码格式不正确");
        }
    }

    private void normalizeCategoryForLevel(
            ErpDtos.MaterialCategoryRequest request,
            int levelNo,
            MaterialCategory parent) {
        validateCategoryCode(request.categoryCode, levelNo);
        int maxNameLength = levelNo == 1 ? 30 : levelNo == 2 ? 40 : 60;
        if (request.categoryName.length() > maxNameLength) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    levelNo + "级分类名称不能超过" + maxNameLength + "个字符");
        }
        if (parent != null) {
            String parentCode = levelNo == 2 ? parent.getCatCode() : parent.getCategoryCode();
            if (!request.categoryCode.startsWith(parentCode + "-")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "分类编码与上级分类不匹配");
            }
        }
        if (levelNo == 1) {
            request.matFlag = null;
        } else {
            request.defaultWarehouseZone = null;
        }
        if (levelNo == 2) {
            if (StringUtils.hasText(request.matFlag)
                    && !MATERIAL_FLAG.matcher(request.matFlag).matches()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "二级分类的物料标识必须为1-9或A-C中的一位字符");
            }
        } else {
            request.matFlag = null;
        }
    }

    private void validateBom(ErpDtos.BomRequest request) {
        require(mapper.findMaterialId(request.productId), "产品物料不存在");
        if (request.items == null || request.items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "至少需要一条BOM明细");
        }
        Set<String> substituteMaterials = new HashSet<>();
        Map<String, Integer> primaryCounts = new HashMap<>();
        for (ErpDtos.BomItemRequest item : request.items) {
            require(mapper.findMaterialId(item.materialId), "BOM物料不存在");
            if (request.productId.equals(item.materialId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BOM产品不能作为自身组件");
            }
            if (!BOM_ITEM_ROLE.matcher(item.itemRole).matches()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BOM物料角色格式不正确");
            }
            if (StringUtils.hasText(item.substituteGroup)) {
                String substituteKey = item.substituteGroup + ":" + item.materialId;
                if (!substituteMaterials.add(substituteKey)) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "同一替代组内不能重复选择物料");
                }
                if (Boolean.TRUE.equals(item.primaryFlag)) {
                    primaryCounts.merge(item.substituteGroup, 1, Integer::sum);
                } else {
                    primaryCounts.putIfAbsent(item.substituteGroup, 0);
                }
            }
        }
        for (Map.Entry<String, Integer> entry : primaryCounts.entrySet()) {
            if (entry.getValue() == 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "替代组“" + entry.getKey() + "”必须指定一个主选物料");
            }
            if (entry.getValue() > 1) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "替代组“" + entry.getKey() + "”只能有一个主选物料");
            }
        }
    }

    private void insertBomItems(Long bomId, ErpDtos.BomRequest request) {
        for (ErpDtos.BomItemRequest item : request.items) {
            mapper.insertBomItem(bomId, item);
        }
    }

    private void normalizeMaterial(
            ErpDtos.MaterialRequest request,
            MaterialView existing) {
        if (!StringUtils.hasText(request.materialCode) && existing != null) {
            request.materialCode = existing.getMaterialCode();
        }
        if (!StringUtils.hasText(request.materialName) && existing != null) {
            request.materialName = existing.getMaterialName();
        }
        if (StringUtils.hasText(request.materialCode)
                && !StringUtils.hasText(request.materialName)
                && request.partName != null) {
            request.materialName = request.partName;
        }
        if (StringUtils.hasText(request.partNo)
                && !StringUtils.hasText(request.partName)) {
            request.materialCode = request.partNo;
        }
        request.partNo = request.materialCode;
        request.partName = request.materialName;
        request.materialCode = StringUtils.hasText(request.materialCode)
                ? request.materialCode.trim().toUpperCase(Locale.ROOT)
                : null;
        request.materialName = StringUtils.hasText(request.materialName)
                ? request.materialName.trim()
                : null;
        request.partNo = request.materialCode;
        request.partName = request.materialName;
        request.specification = trimToNull(request.specification);
        request.specText = trimToNull(request.specText);
        if (request.specification == null) {
            request.specification = request.specText;
        }
        if (request.specText == null) {
            request.specText = request.specification;
        }
        request.brand = trimToNull(request.brand);
        request.seriesCode = trimToNull(request.seriesCode);
        request.productSeries = trimToNull(request.productSeries);
        request.capacitanceCode = trimToNull(request.capacitanceCode);
        request.capacitanceTolerance = trimToNull(request.capacitanceTolerance);
        request.toleranceCode = trimToNull(request.toleranceCode);
        request.voltageCode = trimToNull(request.voltageCode);
        request.caseSizeCode = trimToNull(request.caseSizeCode);
        request.leadType = trimToNull(request.leadType);
        request.formingMethod = trimToNull(request.formingMethod);
        request.formingSize = trimToNull(request.formingSize);
        request.sealMaterial = trimToNull(request.sealMaterial);
        request.coverMaterial = trimToNull(request.coverMaterial);
        request.sleeveMaterial = trimToNull(request.sleeveMaterial);
        request.sleeveColor = trimToNull(request.sleeveColor);
        request.printColor = trimToNull(request.printColor);
        request.brandCode = trimToNull(request.brandCode);
        request.specialCode = trimToNull(request.specialCode);
        request.packageSpec = trimToNull(request.packageSpec);
        request.materialType = StringUtils.hasText(request.materialType)
                ? request.materialType.trim().toUpperCase(Locale.ROOT)
                : "RAW";
        request.materialKind = materialKind(request.materialType, request.materialKind);
        request.materialType = materialType(request.materialKind);
        request.matFlag = trimToNull(request.matFlag);
        if (request.matFlag != null) {
            request.matFlag = request.matFlag.toUpperCase(Locale.ROOT);
            if (request.matFlag.length() != 1) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "物料标识符必须为一位字符");
            }
        }
        if (StringUtils.hasText(request.unitCode)) {
            request.unitCode = request.unitCode.trim().toUpperCase(Locale.ROOT);
        }
        request.standardCost = ErpSupport.decimal(request.standardCost);
        if (request.standardCost == null) {
            request.standardCost = existing != null && existing.getStandardCost() != null
                    ? existing.getStandardCost()
                    : java.math.BigDecimal.ZERO;
        }
        request.salePrice = ErpSupport.decimal(request.salePrice);
        if (request.salePrice == null) {
            request.salePrice = existing != null && existing.getSalePrice() != null
                    ? existing.getSalePrice()
                    : java.math.BigDecimal.ZERO;
        }
        if (request.safetyStock == null) {
            request.safetyStock = request.safeStock;
        }
        request.safetyStock = ErpSupport.decimal(request.safetyStock);
        request.safeStock = request.safetyStock;
        if (request.status == null) {
            request.status = request.isValid;
        }
        request.status = request.status == null ? 1 : request.status;
        request.isValid = request.status;
        request.isBomUse = flagOr(request.isBomUse, "AUXILIARY".equals(request.materialType) ? 0 : 1);
        request.isDanger = flagOr(request.isDanger, 0);
        request.isValuable = flagOr(request.isValuable, 0);
        request.supplierCode = trimToNull(request.supplierCode);
        request.remark = trimToNull(request.remark);
    }

    private Integer materialKind(String materialType, Integer requestedKind) {
        if (requestedKind != null) {
            if (requestedKind < 1 || requestedKind > 3) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "物料种类不正确");
            }
            return requestedKind;
        }
        if ("FINISHED".equals(materialType)) {
            return 2;
        }
        if ("SEMI_FINISHED".equals(materialType)) {
            return 3;
        }
        return 1;
    }

    private String materialType(Integer materialKind) {
        if (Integer.valueOf(2).equals(materialKind)) {
            return "FINISHED";
        }
        if (Integer.valueOf(3).equals(materialKind)) {
            return "SEMI_FINISHED";
        }
        return "RAW";
    }

    private Integer flagOr(Integer value, int defaultValue) {
        int normalized = value == null ? defaultValue : value;
        if (normalized != 0 && normalized != 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料控制标记只能为0或1");
        }
        return normalized;
    }

    private void applyMaterialCategory(
            ErpDtos.MaterialRequest request,
            MaterialCategory category) {
        String categoryCode = category.getCategoryCode();
        if (categoryCode == null || categoryCode.length() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料分类数据不完整");
        }
        request.catCode = category.getCatCode();
        request.subId = category.getSubId();
        request.thirdCode = category.getThirdCode();
        if (!StringUtils.hasText(request.catCode) || request.subId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "物料分类数据不完整");
        }
    }

    private void rebuildMaterialJson(ErpDtos.MaterialRequest request) {
        request.extJson = buildExtJson(request);
        request.parseJson = buildParseJson(request);
    }

    private String buildExtJson(ErpDtos.MaterialRequest request) {
        ObjectNode ext = JSON_MAPPER.createObjectNode();
        if (StringUtils.hasText(request.extJson)) {
            try {
                JsonNode parsed = JSON_MAPPER.readTree(request.extJson);
                if (parsed == null || !parsed.isObject()) {
                    throw jsonExtensionError();
                }
                ext = ((ObjectNode) parsed).deepCopy();
            } catch (JsonProcessingException exception) {
                throw jsonExtensionError();
            }
        }
        putText(ext, "specification", request.specification);
        putText(ext, "brand", request.brand);
        putText(ext, "series_code", request.seriesCode);
        putText(ext, "product_series", request.productSeries);
        putText(ext, "capacitance_code", request.capacitanceCode);
        putDecimal(ext, "nominal_capacitance", request.nominalCapacitance);
        putText(ext, "capacitance_tolerance", request.capacitanceTolerance);
        putText(ext, "tolerance_code", request.toleranceCode);
        putText(ext, "voltage_code", request.voltageCode);
        putDecimal(ext, "rated_voltage", request.ratedVoltage);
        putDecimal(ext, "diameter_mm", request.diameterMm);
        putDecimal(ext, "height_mm", request.heightMm);
        putText(ext, "case_size_code", request.caseSizeCode);
        putText(ext, "lead_type", request.leadType);
        putDecimal(ext, "cp_wire_diameter_mm", request.cpWireDiameterMm);
        putText(ext, "forming_method", request.formingMethod);
        putText(ext, "forming_size", request.formingSize);
        putText(ext, "seal_material", request.sealMaterial);
        putText(ext, "cover_material", request.coverMaterial);
        putText(ext, "sleeve_material", request.sleeveMaterial);
        putText(ext, "sleeve_color", request.sleeveColor);
        putText(ext, "print_color", request.printColor);
        putText(ext, "brand_code", request.brandCode);
        putText(ext, "special_code", request.specialCode);
        putDecimal(ext, "test_frequency_hz", request.testFrequencyHz);
        putText(ext, "package_spec", request.packageSpec);
        putText(ext, "material_type", request.materialType);
        putText(ext, "unit_code", request.unitCode);
        putDecimal(ext, "standard_cost", request.standardCost);
        putDecimal(ext, "sale_price", request.salePrice);
        putText(ext, "material_rule_code", request.resolvedRuleCode);
        putText(ext, "material_rule_version", request.resolvedRuleVersion);
        if (request.ruleInputs == null || request.ruleInputs.isEmpty()) {
            ext.remove("material_rule_inputs");
        } else {
            ext.set("material_rule_inputs", JSON_MAPPER.valueToTree(request.ruleInputs));
        }
        return ext.toString();
    }

    private String buildParseJson(ErpDtos.MaterialRequest request) {
        String code = request.materialCode;
        ObjectNode parsed = JSON_MAPPER.createObjectNode();
        parsed.put("mat_flag", request.matFlag);
        parsed.put("part_no", code);
        putText(parsed, "rule_code", request.resolvedRuleCode);
        putText(parsed, "rule_version", request.resolvedRuleVersion);
        if (request.resolvedRuleCode == null) {
            if (StringUtils.hasText(request.parseJson)) {
                return request.parseJson;
            }
            parsed.put("material_type", request.materialType);
            return parsed.toString();
        }
        Map<String, String> inputs = request.ruleInputs == null
                ? new HashMap<>()
                : request.ruleInputs;
        parsed.set("rule_inputs", JSON_MAPPER.valueToTree(inputs));
        if ("PRODUCT".equals(request.resolvedRuleCode)) {
            parsed.put("material_type", "成品电容");
            putText(parsed, "lead_type_code", ruleValue(inputs, "leadType"));
            putText(parsed, "series_code", ruleValue(inputs, "seriesCode"));
            putText(parsed, "cap_code", ruleValue(inputs, "capacitanceCode"));
            putText(parsed, "tolerance_code", ruleValue(inputs, "toleranceCode"));
            putText(parsed, "voltage_code", ruleValue(inputs, "voltageCode"));
            putText(parsed, "diameter_code", ruleValue(inputs, "diameterCode"));
            putText(parsed, "height_code", ruleValue(inputs, "heightCode"));
            putText(parsed, "plug_code", ruleValue(inputs, "sealCode"));
            putText(parsed, "sleeve_code", ruleValue(inputs, "sleeveCode"));
            putText(parsed, "brand_code", ruleValue(inputs, "brandCode"));
            putText(parsed, "special_code", ruleValue(inputs, "specialCode"));
            putText(parsed, "form_code", ruleValue(inputs, "formingCode"));
            putText(parsed, "form_size_code", ruleValue(inputs, "formingSizeCode"));
            return parsed.toString();
        }

        switch (request.resolvedRuleCode) {
            case "FOIL_ANODE":
                parsed.put("material_type", "阳极箔");
                putText(parsed, "voltage", ruleValue(inputs, "voltage"));
                putText(parsed, "supplier_code", ruleValue(inputs, "supplierCode"));
                putText(parsed, "foil_model", ruleValue(inputs, "foilModel"));
                putMeasurement(parsed, "width", ruleValue(inputs, "widthMm"), "mm");
                break;
            case "FOIL_CATHODE":
                parsed.put("material_type", "阴极箔");
                putText(parsed, "supplier_code", ruleValue(inputs, "supplierCode"));
                putText(parsed, "foil_model", ruleValue(inputs, "foilModel"));
                putMeasurement(parsed, "width", ruleValue(inputs, "widthMm"), "mm");
                break;
            case "PAPER":
                parsed.put("material_type", "电解纸");
                putText(parsed, "thickness_um", ruleValue(inputs, "thicknessUm"));
                putText(parsed, "paper_model", ruleValue(inputs, "paperModel"));
                putMeasurement(parsed, "width", ruleValue(inputs, "widthMm"), "mm");
                break;
            case "LEAD":
                parsed.put("material_type", "引线");
                putText(parsed, "pin_model", ruleValue(inputs, "leadModel"));
                putText(parsed, "grade", ruleValue(inputs, "formingGrade"));
                putText(parsed, "cp_dia_mm", ruleValue(inputs, "wireDiameterMm"));
                putText(parsed, "cp_len_mm", ruleValue(inputs, "wireLengthMm"));
                break;
            case "ELECTROLYTE":
                parsed.put("material_type", "电解液");
                putText(parsed, "liquid_model", ruleValue(inputs, "electrolyteModel"));
                break;
            case "CASE":
                parsed.put("material_type", "铝壳");
                putText(parsed, "diameter_mm", ruleValue(inputs, "diameterMm"));
                putText(parsed, "height_mm", ruleValue(inputs, "heightMm"));
                putText(parsed, "burst_code", ruleValue(inputs, "burstCode"));
                putText(parsed, "neck_code", ruleValue(inputs, "neckCode"));
                break;
            case "RUBBER":
                parsed.put("material_type", "胶塞");
                putText(parsed, "rubber_code",
                        combine(
                                ruleValue(inputs, "rubberMaterial"),
                                ruleValue(inputs, "rubberAppearance")));
                putText(parsed, "diameter_mm", ruleValue(inputs, "diameterMm"));
                putText(parsed, "thick_mm", ruleValue(inputs, "thicknessMm"));
                putText(parsed, "hole_dia_mm", ruleValue(inputs, "holeDiameterMm"));
                break;
            case "SLEEVE":
                parsed.put("material_type", "套管");
                putText(parsed, "diameter_mm", ruleValue(inputs, "diameterMm"));
                putText(parsed, "color_code", ruleValue(inputs, "colorCode"));
                putText(parsed, "sleeve_material_code", ruleValue(inputs, "sleeveMaterial"));
                putText(parsed, "factory_code", ruleValue(inputs, "factoryCode"));
                putText(parsed, "series_code", ruleValue(inputs, "seriesCode"));
                putText(parsed, "cap_code", ruleValue(inputs, "capacitanceCode"));
                putText(parsed, "voltage_code", ruleValue(inputs, "voltageCode"));
                putText(parsed, "print_color_code", ruleValue(inputs, "printColorCode"));
                break;
            case "FOIL_STRIP":
                parsed.put("material_type", "导箔条");
                putText(parsed, "pole_code", ruleValue(inputs, "poleCode"));
                putText(parsed, "thickness_mm", ruleValue(inputs, "thicknessMm"));
                putText(parsed, "width_mm", ruleValue(inputs, "widthMm"));
                break;
            case "COVER":
                parsed.put("material_type", "盖板");
                putText(parsed, "diameter_mm", ruleValue(inputs, "diameterMm"));
                putText(parsed, "thick_mm", ruleValue(inputs, "thicknessMm"));
                putText(parsed, "pin_height_mm", ruleValue(inputs, "pinHeightMm"));
                putText(parsed, "pin_type_code", ruleValue(inputs, "pinTypeCode"));
                break;
            case "GASKET":
                parsed.put("material_type", "垫片");
                putText(parsed, "diameter_mm", ruleValue(inputs, "diameterMm"));
                putText(parsed, "color_code", ruleValue(inputs, "colorCode"));
                putText(parsed, "thick_mm", ruleValue(inputs, "thicknessMm"));
                break;
            case "WASHER":
                parsed.put("material_type", "铝华司");
                putText(parsed, "outer_dia_mm", ruleValue(inputs, "outerDiameterMm"));
                putText(parsed, "inner_dia_mm", ruleValue(inputs, "innerDiameterMm"));
                putText(parsed, "purity_code", ruleValue(inputs, "purity"));
                putText(parsed, "thick_mm", ruleValue(inputs, "thicknessMm"));
                break;
            default:
                parsed.put("material_type", request.materialName);
                putText(parsed, "user_identifier", ruleValue(inputs, "genericIdentifier"));
                break;
        }
        return parsed.toString();
    }

    private String ruleValue(Map<String, String> inputs, String key) {
        return inputs.get(key);
    }

    private String combine(String left, String right) {
        return StringUtils.hasText(left) && StringUtils.hasText(right) ? left + right : null;
    }

    private void putText(ObjectNode node, String key, String value) {
        if (StringUtils.hasText(value)) {
            node.put(key, value.trim());
        } else {
            node.remove(key);
        }
    }

    private void putDecimal(ObjectNode node, String key, java.math.BigDecimal value) {
        if (value != null) {
            node.put(key, value);
        } else {
            node.remove(key);
        }
    }

    private void putMeasurement(
            ObjectNode node,
            String key,
            String value,
            String unit) {
        if (StringUtils.hasText(value)) {
            node.put(key, value + unit);
        }
    }

    private ApiException jsonExtensionError() {
        return new ApiException(HttpStatus.BAD_REQUEST, "物料扩展属性必须为JSON对象");
    }

    private void normalizeCustomerMaterial(ErpDtos.CustomerMaterialRequest request) {
        request.customerPartNo = request.customerPartNo.trim();
        request.customerProductName = trimToNull(request.customerProductName);
        request.customerSpec = trimToNull(request.customerSpec);
        request.status = request.status == null ? 1 : request.status;
        request.remark = trimToNull(request.remark);
    }

    private void normalizeSupplier(ErpDtos.SupplierRequest request, Long excludeId) {
        request.supplierCode = request.supplierCode.trim().toUpperCase(Locale.ROOT);
        request.supplierName = request.supplierName.trim();
        request.materialCode = StringUtils.hasText(request.materialCode)
                ? request.materialCode.trim().toUpperCase(Locale.ROOT)
                : null;
        request.contactName = trimToNull(request.contactName);
        request.mobile = trimToNull(request.mobile);
        request.email = trimToNull(request.email);
        request.address = trimToNull(request.address);
        request.status = request.status == null ? 1 : request.status;
        request.remark = trimToNull(request.remark);
        if (request.materialCode != null) {
            if (!SUPPLIER_MATERIAL_CODE.matcher(request.materialCode).matches()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "料号供货商别必须为 2 位大写字母或数字");
            }
            if (mapper.findSupplierMaterialCodeOwner(request.materialCode, excludeId) != null) {
                throw new ApiException(HttpStatus.CONFLICT, "料号供货商别已被其他供应商使用");
            }
        }
    }

    private void validateMaterialRuleSupplier(
            MaterialCategory category,
            Map<String, String> ruleInputs) {
        if (!materialCodeRuleService.requiresSupplierSelection(category)
                || ruleInputs == null) {
            return;
        }
        String supplierMaterialCode = trimToNull(ruleInputs.get("supplierCode"));
        if (supplierMaterialCode == null) {
            return;
        }
        supplierMaterialCode = supplierMaterialCode.toUpperCase(Locale.ROOT);
        if (SUPPLIER_MATERIAL_CODE.matcher(supplierMaterialCode).matches()
                && mapper.findSupplierIdByMaterialCode(supplierMaterialCode) == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "供货商别未关联有效供应商，请先在供应商档案中维护料号供货商别");
        }
    }

    private void validateDefaultSupplier(String supplierCode) {
        if (StringUtils.hasText(supplierCode)
                && mapper.findActiveSupplierIdByCode(supplierCode.trim()) == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "默认供应商不存在或已停用");
        }
    }

    private void validateCustomerMaterialReferences(ErpDtos.CustomerMaterialRequest request) {
        require(mapper.findCustomerId(request.customerId), "客户不存在");
        require(mapper.findMaterialId(request.materialId), "内部产品不存在");
        if (!"FINISHED".equals(mapper.findMaterialType(request.materialId))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "客户料号只能映射成品物料");
        }
    }

    private void normalizeBom(ErpDtos.BomRequest request) {
        request.bomCode = request.bomCode.trim();
        request.versionNo = StringUtils.hasText(request.versionNo)
                ? request.versionNo.trim().toUpperCase(Locale.ROOT)
                : "V1.0";
        request.status = StringUtils.hasText(request.status)
                ? request.status.trim().toUpperCase(Locale.ROOT)
                : "ACTIVE";
        request.baseOutputQuantity = request.baseOutputQuantity == null
                ? java.math.BigDecimal.ONE
                : request.baseOutputQuantity;
        request.processSpec = trimToNull(request.processSpec);
        request.specialRequirement = trimToNull(request.specialRequirement);
        request.remark = trimToNull(request.remark);
        if (request.items == null) {
            request.items = new java.util.ArrayList<>();
        }
        for (ErpDtos.BomItemRequest item : request.items) {
            item.itemRole = StringUtils.hasText(item.itemRole)
                    ? item.itemRole.trim().toUpperCase(Locale.ROOT)
                    : "COMPONENT";
            item.substituteGroup = trimToNull(item.substituteGroup);
            item.primaryFlag = item.primaryFlag == null ? Boolean.TRUE : item.primaryFlag;
            item.materialSpecConstraint = trimToNull(item.materialSpecConstraint);
            item.processParams = trimToNull(item.processParams);
            item.lossRate = ErpSupport.decimal(item.lossRate);
            item.sortNo = item.sortNo == null ? 0 : item.sortNo;
            item.remark = trimToNull(item.remark);
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private MaterialView material(Long id) {
        return unique(materials(), MaterialView::getId, id, "物料不存在");
    }

    private SupplierView supplier(Long id) {
        return unique(suppliers(), SupplierView::getId, id, "供应商不存在");
    }

    private CustomerView customer(Long id) {
        return unique(customers(), CustomerView::getId, id, "客户不存在");
    }

    private CustomerMaterialView customerMaterial(Long id) {
        return unique(customerMaterials(), CustomerMaterialView::getId, id, "客户料号映射不存在");
    }

    private WarehouseView warehouse(Long id) {
        return unique(warehouses(), WarehouseView::getId, id, "仓库不存在");
    }

    private <T> T unique(
            List<T> rows,
            Function<T, Long> idGetter,
            Long id,
            String message) {
        for (T row : rows) {
            if (id.equals(idGetter.apply(row))) {
                return row;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, message);
    }

    private void require(Object value, String message) {
        if (value == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private Long idOf(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "数据保存失败");
        }
        return id;
    }
}
