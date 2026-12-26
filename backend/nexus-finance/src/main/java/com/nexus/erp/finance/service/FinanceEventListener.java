package com.nexus.erp.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.finance.entity.FinPayable;
import com.nexus.erp.finance.entity.FinReceivable;
import com.nexus.erp.finance.mapper.FinPayableMapper;
import com.nexus.erp.finance.mapper.FinReceivableMapper;
import com.nexus.erp.procurement.event.PurchaseReceiptCompletedEvent;
import com.nexus.erp.sales.event.SalesReturnApprovedEvent;
import com.nexus.erp.sales.event.SalesShipmentCompletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Listens to synchronous in-transaction domain events from procurement and sales
 * to automatically generate AR/AP ledgers and offset sales returns.
 */
@Component
@RequiredArgsConstructor
public class FinanceEventListener {

    private final FinReceivableMapper receivableMapper;
    private final FinPayableMapper payableMapper;
    private final SegmentIdGenerator idGenerator;

    @EventListener
    public void onSalesShipmentCompleted(SalesShipmentCompletedEvent event) {
        int creditDays = event.creditDays() != null ? event.creditDays() : 30;
        LocalDate dueDate = (event.shippedAt() != null ? event.shippedAt().toLocalDate() : LocalDate.now())
                .plusDays(creditDays);

        FinReceivable ar = new FinReceivable();
        ar.setArNo(idGenerator.nextCode("ar_no", "AR"));
        ar.setCustomerId(event.customerId());
        ar.setSoId(event.soId());
        ar.setShipmentId(event.shipmentId());
        ar.setDeptId(event.deptId());
        ar.setOwnerId(event.ownerId());
        ar.setTotalAmount(event.totalAmount());
        ar.setReceivedAmount(BigDecimal.ZERO);
        ar.setUnpaidAmount(event.totalAmount());
        ar.setDueDate(dueDate);
        ar.setStatus("UNPAID");
        receivableMapper.insert(ar);
    }

    @EventListener
    public void onPurchaseReceiptCompleted(PurchaseReceiptCompletedEvent event) {
        int termsDays = event.paymentTermsDays() != null ? event.paymentTermsDays() : 30;
        LocalDate dueDate = (event.receivedAt() != null ? event.receivedAt().toLocalDate() : LocalDate.now())
                .plusDays(termsDays);

        FinPayable ap = new FinPayable();
        ap.setApNo(idGenerator.nextCode("ap_no", "AP"));
        ap.setSupplierId(event.supplierId());
        ap.setPoId(event.poId());
        ap.setReceiptId(event.receiptId());
        ap.setDeptId(event.deptId());
        ap.setOwnerId(event.ownerId());
        ap.setTotalAmount(event.totalAmount());
        ap.setPaidAmount(BigDecimal.ZERO);
        ap.setUnpaidAmount(event.totalAmount());
        ap.setDueDate(dueDate);
        ap.setStatus("UNPAID");
        payableMapper.insert(ap);
    }

    @EventListener
    public void onSalesReturnApproved(SalesReturnApprovedEvent event) {
        BigDecimal toOffset = event.totalAmount();
        if (toOffset == null || toOffset.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        List<FinReceivable> openArs = receivableMapper.selectList(
                new LambdaQueryWrapper<FinReceivable>()
                        .eq(FinReceivable::getSoId, event.soId())
                        .in(FinReceivable::getStatus, List.of("UNPAID", "PARTIAL_PAID"))
                        .orderByAsc(FinReceivable::getId)
        );
        for (FinReceivable ar : openArs) {
            if (toOffset.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal deduct = toOffset.min(ar.getUnpaidAmount());
            ar.setTotalAmount(ar.getTotalAmount().subtract(deduct));
            ar.setUnpaidAmount(ar.getUnpaidAmount().subtract(deduct));
            if (ar.getTotalAmount().compareTo(BigDecimal.ZERO) == 0) {
                ar.setStatus("CANCELLED");
            } else if (ar.getUnpaidAmount().compareTo(BigDecimal.ZERO) == 0) {
                ar.setStatus("PAID");
            }
            receivableMapper.updateById(ar);
            toOffset = toOffset.subtract(deduct);
        }
    }
}
