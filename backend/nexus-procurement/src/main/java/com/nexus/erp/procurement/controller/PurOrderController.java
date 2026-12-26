package com.nexus.erp.procurement.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.procurement.dto.PurOrderDetailVO;
import com.nexus.erp.procurement.dto.PurOrderSaveRequest;
import com.nexus.erp.procurement.entity.PurOrder;
import com.nexus.erp.procurement.service.PurOrderService;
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
@RequestMapping("/api/v1/procurement/orders")
@RequiredArgsConstructor
public class PurOrderController {

    private final PurOrderService orderService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('procurement:po:view')")
    public R<PageResult<PurOrder>> page(@Valid PageQuery query,
                                        @RequestParam(required = false) Long supplierId,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String keyword) {
        return R.ok(orderService.page(query, supplierId, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('procurement:po:view')")
    public R<PurOrderDetailVO> detail(@PathVariable Long id) {
        return R.ok(orderService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('procurement:po:create')")
    @OperationLog(module = "procurement", action = "po:create")
    public R<Long> create(@Valid @RequestBody PurOrderSaveRequest request) {
        return R.ok(orderService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('procurement:po:update')")
    @OperationLog(module = "procurement", action = "po:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody PurOrderSaveRequest request) {
        orderService.update(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPerm('procurement:po:create')")
    @OperationLog(module = "procurement", action = "po:submit")
    public R<Void> submit(@PathVariable Long id) {
        orderService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPerm('procurement:po:approve')")
    @OperationLog(module = "procurement", action = "po:approve")
    public R<Void> approve(@PathVariable Long id) {
        orderService.approve(id);
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPerm('procurement:po:approve')")
    @OperationLog(module = "procurement", action = "po:reject")
    public R<Void> reject(@PathVariable Long id, @RequestParam(required = false) String remark) {
        orderService.reject(id, remark);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPerm('procurement:po:update')")
    @OperationLog(module = "procurement", action = "po:cancel")
    public R<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return R.ok();
    }
}
