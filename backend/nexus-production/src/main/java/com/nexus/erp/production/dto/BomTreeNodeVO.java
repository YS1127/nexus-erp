package com.nexus.erp.production.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class BomTreeNodeVO {

    private Long itemId;
    private String itemCode;
    private String itemName;
    private String itemType;
    private String unit;
    private BigDecimal qtyPerUnit;
    private BigDecimal scrapRate;
    private int level;
    private List<BomTreeNodeVO> children = new ArrayList<>();
}
