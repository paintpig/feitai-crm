package com.feitai.crm.model.quality;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QualityReferences {

    private String stage;
    private List<QualitySourceOption> sources = new ArrayList<>();
}
