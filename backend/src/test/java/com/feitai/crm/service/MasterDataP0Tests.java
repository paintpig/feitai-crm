package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Collections;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ErpDtos;
import com.feitai.crm.mapper.ErpMasterMapper;
import com.feitai.crm.model.master.MaterialCategory;
import com.feitai.crm.model.master.MaterialView;
import com.feitai.crm.model.master.UnitView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class MasterDataP0Tests {

    @Mock
    private ErpMasterMapper mapper;

    @Spy
    private MaterialCodeRuleService materialCodeRuleService = new MaterialCodeRuleService();

    @InjectMocks
    private ErpMasterService service;

    @Test
    void clientSuppliedProductIdentityIsReplacedByServerRule() {
        ErpDtos.MaterialRequest request = finishedMaterial("CLIENT-CODE");
        request.materialName = "客户端伪造名称";
        when(mapper.findActiveUnitByCode("PCS")).thenReturn(activeUnit());
        when(mapper.findCategory(99L)).thenReturn(finishedCategory());
        when(mapper.findMaterialIdByCode("RHS121M2G18303V1AZCZ30"))
                .thenReturn(null, 9L);

        MaterialView saved = new MaterialView();
        saved.setId(9L);
        saved.setMaterialCode("RHS121M2G18303V1AZCZ30");
        saved.setMaterialName("CD11系列引线电容");
        saved.setMaterialType("FINISHED");
        when(mapper.materials()).thenReturn(Collections.singletonList(saved));

        MaterialView result = service.createMaterial(request);

        assertEquals(9L, result.getId());
        assertEquals("RHS121M2G18303V1AZCZ30", request.materialCode);
        assertEquals("CD11系列引线电容", request.materialName);
        assertEquals("F", request.matFlag);
        verify(mapper).insertMaterial(request);
    }

    @Test
    void validCapacitorPartNumberIsPersistedWithTechnicalAttributes() {
        ErpDtos.MaterialRequest request = finishedMaterial("CLIENT-CODE");
        request.brand = "FETAICON";
        request.ratedVoltage = new BigDecimal("160");
        request.nominalCapacitance = new BigDecimal("220");
        when(mapper.findActiveUnitByCode("PCS")).thenReturn(activeUnit());
        when(mapper.findCategory(99L)).thenReturn(finishedCategory());
        when(mapper.findMaterialIdByCode("RHS121M2G18303V1AZCZ30"))
                .thenReturn(null, 9L);

        MaterialView saved = new MaterialView();
        saved.setId(9L);
        saved.setMaterialCode("RHS121M2G18303V1AZCZ30");
        saved.setMaterialName(request.materialName);
        saved.setMaterialType("FINISHED");
        when(mapper.materials()).thenReturn(Collections.singletonList(saved));

        MaterialView result = service.createMaterial(request);

        assertEquals(9L, result.getId());
        verify(mapper).insertMaterial(request);
        verify(mapper).syncMaterialCompatibility(9L);
    }

    @Test
    void materialCannotReferenceNonLeafCategory() {
        ErpDtos.MaterialRequest request = finishedMaterial("CLIENT-CODE");
        when(mapper.findActiveUnitByCode("PCS")).thenReturn(activeUnit());
        MaterialCategory category = finishedCategory();
        category.setLevelNo(1);
        when(mapper.findCategory(99L)).thenReturn(category);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.createMaterial(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(mapper, never()).insertMaterial(any());
    }

    @Test
    void categoryCannotBeCreatedBelowThirdLevel() {
        ErpDtos.MaterialCategoryRequest request = new ErpDtos.MaterialCategoryRequest();
        request.parentId = 10L;
        request.categoryCode = "01-01-01-01";
        request.categoryName = "四级分类";

        com.feitai.crm.model.master.MaterialCategory parent =
                new com.feitai.crm.model.master.MaterialCategory();
        parent.setId(10L);
        parent.setLevelNo(3);
        parent.setStatus(1);
        when(mapper.findCategoryIdByCode(request.categoryCode, null)).thenReturn(null);
        when(mapper.findCategory(10L)).thenReturn(parent);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.createCategory(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(mapper, never()).insertCategory(any(), any());
    }

    @Test
    void substituteGroupRejectsMultiplePrimaryMaterials() {
        ErpDtos.BomRequest request = new ErpDtos.BomRequest();
        request.bomCode = "BOM-CAP-160V220";
        request.productId = 1L;
        request.items.add(bomItem(2L, "PAPER-1", true));
        request.items.add(bomItem(3L, "PAPER-1", true));
        when(mapper.findMaterialId(1L)).thenReturn(1L);
        when(mapper.findMaterialId(2L)).thenReturn(2L);
        when(mapper.findMaterialId(3L)).thenReturn(3L);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.createBom(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(mapper, never()).insertBom(
                any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void customerPartNumberCanOnlyMapFinishedProduct() {
        ErpDtos.CustomerMaterialRequest request = new ErpDtos.CustomerMaterialRequest();
        request.customerId = 1L;
        request.materialId = 2L;
        request.customerPartNo = "CUSTOMER-CAP-001";
        when(mapper.findCustomerId(1L)).thenReturn(1L);
        when(mapper.findMaterialId(2L)).thenReturn(2L);
        when(mapper.findMaterialType(2L)).thenReturn("RAW");

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.createCustomerMaterial(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(mapper, never()).insertCustomerMaterial(any());
    }

    private ErpDtos.MaterialRequest finishedMaterial(String materialCode) {
        ErpDtos.MaterialRequest request = new ErpDtos.MaterialRequest();
        request.materialCode = materialCode;
        request.materialName = "铝电解电容器";
        request.materialType = "FINISHED";
        request.unitCode = "PCS";
        request.categoryId = 99L;
        java.util.Map<String, String> inputs = new java.util.LinkedHashMap<>();
        inputs.put("leadType", "R");
        inputs.put("seriesCode", "HS");
        inputs.put("capacitanceCode", "121");
        inputs.put("toleranceCode", "M");
        inputs.put("voltageCode", "2G");
        inputs.put("diameterCode", "18");
        inputs.put("heightCode", "30");
        inputs.put("sealCode", "3");
        inputs.put("sleeveCode", "V");
        inputs.put("brandCode", "1");
        inputs.put("specialCode", "AZ");
        inputs.put("formingCode", "CZ");
        inputs.put("formingSizeCode", "30");
        request.ruleInputs = inputs;
        return request;
    }

    private MaterialCategory finishedCategory() {
        MaterialCategory category = new MaterialCategory();
        category.setId(99L);
        category.setCategoryCode("99-01-01");
        category.setCatCode("99");
        category.setSubId(1L);
        category.setThirdCode("99-01-01");
        category.setCategoryName("CD11系列引线电容");
        category.setCategoryPath("成品 / 引线式电容 / CD11系列引线电容");
        category.setLevelNo(3);
        category.setStatus(1);
        return category;
    }

    private UnitView activeUnit() {
        return new UnitView(1L, "PCS", "只", 4);
    }

    private ErpDtos.BomItemRequest bomItem(
            Long materialId,
            String substituteGroup,
            boolean primary) {
        ErpDtos.BomItemRequest item = new ErpDtos.BomItemRequest();
        item.materialId = materialId;
        item.itemRole = "PAPER_1";
        item.substituteGroup = substituteGroup;
        item.primaryFlag = primary;
        item.quantity = BigDecimal.ONE;
        return item;
    }
}
