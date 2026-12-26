package com.nexus.erp.procurement.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Spring internal domain event published when a purchase receipt is completed.
 * Consumed by nexus-finance to automatically create Accounts Payable (fin_payable).
 */
public record PurchaseReceiptCompletedEvent(
        Long tenantId,
        Long receiptId,
        String receiptNo,
        Long poId,
        Long supplierId,
        Integer paymentTermsDays,
        BigDecimal totalAmount,
        Long deptId,
        Long ownerId,
        LocalDateTime receivedAt
) {
}
