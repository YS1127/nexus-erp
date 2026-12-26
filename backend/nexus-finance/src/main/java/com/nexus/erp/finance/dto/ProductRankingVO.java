package com.nexus.erp.finance.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductRankingVO {

    private Long itemId;
    private String itemCode;
    private String itemName;
    private BigDecimal shippedQty;
    private BigDecimal salesRevenue;
    private BigDecimal salesCost;
    private BigDecimal grossProfit;
    private BigDecimal grossMarginPct;
}
