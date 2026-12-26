package com.nexus.erp.inventory.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.inventory.dto.StockAdjustRequest;
import com.nexus.erp.inventory.dto.StockBalanceVO;
import com.nexus.erp.inventory.entity.InvStockTxn;
import com.nexus.erp.inventory.service.InvStockService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory/stocks")
@RequiredArgsConstructor
public class InvStockController {

    private final InvStockService stockService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:stock:view')")
    public R<PageResult<StockBalanceVO>> page(@Valid PageQuery query,
                                              @RequestParam(required = false) String itemType,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Boolean onlyBelowSafety) {
        return R.ok(stockService.pageStocks(query, itemType, keyword, onlyBelowSafety));
    }

    @GetMapping("/alerts")
    @PreAuthorize("@ss.hasPerm('inventory:stock:view')")
    public R<List<StockBalanceVO>> alerts(@RequestParam(required = false) String itemType,
                                          @RequestParam(required = false) String keyword) {
        return R.ok(stockService.listAlerts(itemType, keyword));
    }

    @GetMapping("/txns")
    @PreAuthorize("@ss.hasPerm('inventory:stock:view')")
    public R<PageResult<InvStockTxn>> txns(@Valid PageQuery query,
                                           @RequestParam(required = false) Long itemId,
                                           @RequestParam(required = false) String txnType,
                                           @RequestParam(required = false) String refNo) {
        return R.ok(stockService.pageTxns(query, itemId, txnType, refNo));
    }

    @PostMapping("/inbound")
    @PreAuthorize("@ss.hasPerm('inventory:stock:adjust')")
    @OperationLog(module = "inventory", action = "stock:manual-inbound")
    public R<Void> manualInbound(@Valid @RequestBody StockAdjustRequest request) {
        stockService.inbound(request.getItemId(), request.getQty(), "MANUAL_IN",
                request.getUnitCost(), "MANUAL", null, null, request.getRemark());
        return R.ok();
    }

    @PostMapping("/outbound")
    @PreAuthorize("@ss.hasPerm('inventory:stock:adjust')")
    @OperationLog(module = "inventory", action = "stock:manual-outbound")
    public R<Void> manualOutbound(@Valid @RequestBody StockAdjustRequest request) {
        stockService.outboundAvailable(request.getItemId(), request.getQty(), "MANUAL_OUT",
                "MANUAL", null, null, request.getRemark());
        return R.ok();
    }
}
