package com.nexus.erp.production.dto;

import com.nexus.erp.production.entity.ProdBom;
import com.nexus.erp.production.entity.ProdBomItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BomDetailVO {

    private ProdBom bom;
    private List<ProdBomItem> items;
}
