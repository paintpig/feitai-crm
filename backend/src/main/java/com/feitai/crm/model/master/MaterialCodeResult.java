package com.feitai.crm.model.master;

import java.util.LinkedHashMap;
import java.util.Map;

import lombok.Data;

@Data
public class MaterialCodeResult {

    private String materialCode;
    private String materialName;
    private String matFlag;
    private Integer materialKind;
    private String ruleCode;
    private String ruleVersion;
    private Map<String, String> ruleInputs = new LinkedHashMap<>();
}
