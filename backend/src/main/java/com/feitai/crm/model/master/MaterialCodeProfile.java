package com.feitai.crm.model.master;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class MaterialCodeProfile {

    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private String categoryPath;
    private Integer materialKind;
    private String ruleCode;
    private String ruleName;
    private String ruleVersion;
    private String sourceDocument;
    private boolean officialRule;
    private boolean codeReadOnly = true;
    private boolean nameReadOnly = true;
    private String codePrefix;
    private String example;
    private String description;
    private List<String> segments = new ArrayList<>();
    private List<MaterialCodeField> fields = new ArrayList<>();
}
