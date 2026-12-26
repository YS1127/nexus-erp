package com.nexus.erp.finance.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.finance.dto.PaymentWriteOffRequest;
import com.nexus.erp.finance.entity.FinPayable;
import com.nexus.erp.finance.entity.FinPaymentRecord;
import com.nexus.erp.finance.entity.FinReceivable;
import com.nexus.erp.finance.service.FinLedgerService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/finance")
@RequiredArgsConstructor
public class FinLedgerController {

    private final FinLedgerService ledgerService;

    @GetMapping("/receivables")
    @PreAuthorize("@ss.hasPerm('finance:ar:view')")
    public R<PageResult<FinReceivable>> pageReceivables(@Valid PageQuery query,
                                                        @RequestParam(required = false) Long customerId,
                                                        @RequestParam(required = false) Long soId,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) Boolean overdueOnly,
                                                        @RequestParam(required = false) String keyword) {
        return R.ok(ledgerService.pageReceivables(query, customerId, soId, status, overdueOnly, keyword));
    }

    @GetMapping("/payables")
    @PreAuthorize("@ss.hasPerm('finance:ap:view')")
    public R<PageResult<FinPayable>> pagePayables(@Valid PageQuery query,
                                                  @RequestParam(required = false) Long supplierId,
                                                  @RequestParam(required = false) Long poId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) Boolean overdueOnly,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(ledgerService.pagePayables(query, supplierId, poId, status, overdueOnly, keyword));
    }

    @GetMapping("/payments")
    @PreAuthorize("@ss.hasPerm('finance:payment:view')")
    public R<PageResult<FinPaymentRecord>> pagePayments(@Valid PageQuery query,
                                                        @RequestParam(required = false) String direction,
                                                        @RequestParam(required = false) String refType,
                                                        @RequestParam(required = false) Long refId) {
        return R.ok(ledgerService.pagePayments(query, direction, refType, refId));
    }

    @PostMapping("/payments/receive")
    @PreAuthorize("@ss.hasPerm('finance:payment:create')")
    @OperationLog(module = "finance", action = "payment:receive-ar")
    public R<Long> registerReceipt(@Valid @RequestBody PaymentWriteOffRequest request) {
        return R.ok(ledgerService.registerReceipt(request));
    }

    @PostMapping("/payments/pay")
    @PreAuthorize("@ss.hasPerm('finance:payment:create')")
    @OperationLog(module = "finance", action = "payment:pay-ap")
    public R<Long> registerPayment(@Valid @RequestBody PaymentWriteOffRequest request) {
        return R.ok(ledgerService.registerPayment(request));
    }
}
