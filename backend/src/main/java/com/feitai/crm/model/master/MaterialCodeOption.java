package com.feitai.crm.model.master;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaterialCodeOption {

    private String value;
    private String label;
    private String parentValue;

    public MaterialCodeOption(String value, String label) {
        this(value, label, null);
    }
}
