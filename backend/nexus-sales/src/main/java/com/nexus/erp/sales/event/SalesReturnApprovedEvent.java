package com.nexus.erp.sales.event;

import java.math.BigDecimal;

/**
 * Published when a sales return is approved; consumed by nexus-finance to offset unpaid receivables.
 */
public record SalesReturnApprovedEvent(
        Long tenantId,
        Long returnId,
        String returnNo,
        Long soId,
        Long customerId,
        BigDecimal totalAmount
) {
}
