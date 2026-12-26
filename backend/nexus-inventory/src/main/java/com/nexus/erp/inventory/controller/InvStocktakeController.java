package com.nexus.erp.inventory.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.inventory.dto.StocktakeCreateRequest;
import com.nexus.erp.inventory.dto.StocktakeDetailVO;
import com.nexus.erp.inventory.entity.InvStocktake;
import com.nexus.erp.inventory.service.InvStocktakeService;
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

@RestController
@RequestMapping("/api/v1/inventory/stocktakes")
@RequiredArgsConstructor
public class InvStocktakeController {

    private final InvStocktakeService stocktakeService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:view')")
    public R<PageResult<InvStocktake>> page(@Valid PageQuery query,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword) {
        return R.ok(stocktakeService.page(query, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:view')")
    public R<StocktakeDetailVO> detail(@PathVariable Long id) {
        return R.ok(stocktakeService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:create')")
    @OperationLog(module = "inventory", action = "stocktake:create")
    public R<Long> create(@Valid @RequestBody StocktakeCreateRequest request) {
        return R.ok(stocktakeService.create(request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:create')")
    @OperationLog(module = "inventory", action = "stocktake:submit")
    public R<Void> submit(@PathVariable Long id) {
        stocktakeService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:approve')")
    @OperationLog(module = "inventory", action = "stocktake:approve")
    public R<Void> approve(@PathVariable Long id) {
        stocktakeService.approve(id);
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPerm('inventory:stocktake:approve')")
    @OperationLog(module = "inventory", action = "stocktake:reject")
    public R<Void> reject(@PathVariable Long id, @RequestParam(required = false) String remark) {
        stocktakeService.reject(id, remark);
        return R.ok();
    }
}
