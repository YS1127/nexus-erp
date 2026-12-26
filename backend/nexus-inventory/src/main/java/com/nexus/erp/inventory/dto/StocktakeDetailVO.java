package com.nexus.erp.inventory.dto;

import com.nexus.erp.inventory.entity.InvStocktake;
import com.nexus.erp.inventory.entity.InvStocktakeItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StocktakeDetailVO {

    private InvStocktake stocktake;
    private List<InvStocktakeItem> items;
}
