package com.nexus.erp.procurement.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.procurement.dto.PurReceiptCreateRequest;
import com.nexus.erp.procurement.dto.PurReceiptDetailVO;
import com.nexus.erp.procurement.dto.SupplierReconciliationVO;
import com.nexus.erp.procurement.entity.PurReceipt;
import com.nexus.erp.procurement.service.PurReceiptService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/procurement/receipts")
@RequiredArgsConstructor
public class PurReceiptController {

    private final PurReceiptService receiptService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('procurement:receipt:view')")
    public R<PageResult<PurReceipt>> page(@Valid PageQuery query,
                                          @RequestParam(required = false) Long supplierId,
                                          @RequestParam(required = false) Long poId,
                                          @RequestParam(required = false) String keyword) {
        return R.ok(receiptService.page(query, supplierId, poId, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('procurement:receipt:view')")
    public R<PurReceiptDetailVO> detail(@PathVariable Long id) {
        return R.ok(receiptService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('procurement:receipt:create')")
    @OperationLog(module = "procurement", action = "receipt:create")
    public R<Long> receive(@Valid @RequestBody PurReceiptCreateRequest request) {
        return R.ok(receiptService.receive(request));
    }

    @GetMapping("/reconciliation")
    @PreAuthorize("@ss.hasPerm('procurement:receipt:view')")
    public R<List<SupplierReconciliationVO>> reconciliation(@RequestParam(required = false) Long supplierId) {
        return R.ok(receiptService.reconciliation(supplierId));
    }
}
