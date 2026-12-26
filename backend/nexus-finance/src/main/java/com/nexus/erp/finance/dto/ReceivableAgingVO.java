package com.nexus.erp.finance.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ReceivableAgingVO {

    private BigDecimal avgCollectionDays;
    private BigDecimal totalUnpaid;
    private BigDecimal notOverdueAmount;
    private BigDecimal overdue0To30Days;
    private BigDecimal overdue31To60Days;
    private BigDecimal overdueOver60Days;
}
