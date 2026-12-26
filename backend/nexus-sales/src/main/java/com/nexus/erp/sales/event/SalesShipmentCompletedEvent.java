package com.nexus.erp.sales.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Published when a sales shipment is created; consumed by nexus-finance to auto-create Accounts Receivable.
 */
public record SalesShipmentCompletedEvent(
        Long tenantId,
        Long shipmentId,
        String shipmentNo,
        Long soId,
        Long customerId,
        Integer creditDays,
        BigDecimal totalAmount,
        Long deptId,
        Long ownerId,
        LocalDateTime shippedAt
) {
}
