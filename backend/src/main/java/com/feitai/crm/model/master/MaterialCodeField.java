package com.feitai.crm.model.master;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class MaterialCodeField {

    private String key;
    private String label;
    private String type;
    private boolean required = true;
    private boolean readOnly;
    private String placeholder;
    private String help;
    private String unit;
    private Integer minLength;
    private Integer maxLength;
    private String dependsOn;
    private List<MaterialCodeOption> options = new ArrayList<>();

    public MaterialCodeField(
            String key,
            String label,
            String type,
            String placeholder,
            String help) {
        this.key = key;
        this.label = label;
        this.type = type;
        this.placeholder = placeholder;
        this.help = help;
    }

    public MaterialCodeField withUnit(String value) {
        this.unit = value;
        return this;
    }

    public MaterialCodeField withMaxLength(Integer value) {
        this.maxLength = value;
        return this;
    }

    public MaterialCodeField withMinLength(Integer value) {
        this.minLength = value;
        return this;
    }

    public MaterialCodeField withDependsOn(String value) {
        this.dependsOn = value;
        return this;
    }

    public MaterialCodeField withOptions(List<MaterialCodeOption> value) {
        this.options = value;
        return this;
    }
}
