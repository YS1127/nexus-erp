package com.nexus.erp.sales.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.sales.dto.SalOrderDetailVO;
import com.nexus.erp.sales.dto.SalOrderSaveRequest;
import com.nexus.erp.sales.entity.SalOrder;
import com.nexus.erp.sales.service.SalOrderService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sales/orders")
@RequiredArgsConstructor
public class SalOrderController {

    private final SalOrderService orderService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:order:view')")
    public R<PageResult<SalOrder>> page(@Valid PageQuery query,
                                        @RequestParam(required = false) Long customerId,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String keyword) {
        return R.ok(orderService.page(query, customerId, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:order:view')")
    public R<SalOrderDetailVO> detail(@PathVariable Long id) {
        return R.ok(orderService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:order:create')")
    @OperationLog(module = "sales", action = "order:create")
    public R<Long> create(@Valid @RequestBody SalOrderSaveRequest request) {
        return R.ok(orderService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:order:update')")
    @OperationLog(module = "sales", action = "order:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody SalOrderSaveRequest request) {
        orderService.update(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPerm('sales:order:create')")
    @OperationLog(module = "sales", action = "order:submit")
    public R<Void> submit(@PathVariable Long id) {
        orderService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPerm('sales:order:approve')")
    @OperationLog(module = "sales", action = "order:approve")
    public R<Void> approve(@PathVariable Long id) {
        orderService.approve(id);
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPerm('sales:order:approve')")
    @OperationLog(module = "sales", action = "order:reject")
    public R<Void> reject(@PathVariable Long id, @RequestParam(required = false) String remark) {
        orderService.reject(id, remark);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPerm('sales:order:update')")
    @OperationLog(module = "sales", action = "order:cancel")
    public R<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return R.ok();
    }
}
