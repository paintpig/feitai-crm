package com.feitai.crm.model.warehouse;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class WarehouseCheckDetail extends WarehouseCheck {

    private List<WarehouseCheckItem> items;
}
