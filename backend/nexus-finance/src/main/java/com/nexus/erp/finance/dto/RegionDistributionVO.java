package com.nexus.erp.finance.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RegionDistributionVO {

    private String region;
    private long orderCount;
    private BigDecimal salesRevenue;
    private BigDecimal grossProfit;
}
