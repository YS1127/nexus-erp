package com.nexus.erp.inventory.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StockBalanceVO {

    private Long itemId;
    private String itemCode;
    private String itemName;
    private String itemType;
    private String category;
    private String unit;
    private BigDecimal standardCost;
    private BigDecimal safetyStock;
    private BigDecimal totalQty;
    private BigDecimal lockedQty;
    private BigDecimal availableQty;
    private boolean belowSafety;
}
