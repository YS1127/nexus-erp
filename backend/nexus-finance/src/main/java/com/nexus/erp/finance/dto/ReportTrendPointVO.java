package com.nexus.erp.finance.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportTrendPointVO {

    private String period;
    private BigDecimal procurementCost;
    private BigDecimal salesRevenue;
    private BigDecimal grossProfit;
}
