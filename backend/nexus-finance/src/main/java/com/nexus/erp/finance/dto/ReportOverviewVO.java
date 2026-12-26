package com.nexus.erp.finance.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ReportOverviewVO {

    private BigDecimal procurementCost;
    private BigDecimal productionStandardCost;
    private BigDecimal productionActualMaterialCost;
    private BigDecimal salesRevenue;
    private BigDecimal salesReturnAmount;
    private BigDecimal netSalesRevenue;
    private BigDecimal salesCost;
    private BigDecimal grossProfit;
    private BigDecimal grossMarginPct;
    private BigDecimal arTotalUnpaid;
    private BigDecimal apTotalUnpaid;
    private BigDecimal avgCollectionDays;
}
