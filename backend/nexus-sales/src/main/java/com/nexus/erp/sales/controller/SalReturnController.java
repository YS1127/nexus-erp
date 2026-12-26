package com.nexus.erp.sales.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.sales.dto.SalReturnCreateRequest;
import com.nexus.erp.sales.dto.SalReturnDetailVO;
import com.nexus.erp.sales.entity.SalReturn;
import com.nexus.erp.sales.service.SalReturnService;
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
@RequestMapping("/api/v1/sales/returns")
@RequiredArgsConstructor
public class SalReturnController {

    private final SalReturnService returnService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:return:view')")
    public R<PageResult<SalReturn>> page(@Valid PageQuery query,
                                         @RequestParam(required = false) Long customerId,
                                         @RequestParam(required = false) Long soId,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword) {
        return R.ok(returnService.page(query, customerId, soId, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:return:view')")
    public R<SalReturnDetailVO> detail(@PathVariable Long id) {
        return R.ok(returnService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:return:create')")
    @OperationLog(module = "sales", action = "return:create")
    public R<Long> create(@Valid @RequestBody SalReturnCreateRequest request) {
        return R.ok(returnService.create(request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPerm('sales:return:create')")
    @OperationLog(module = "sales", action = "return:submit")
    public R<Void> submit(@PathVariable Long id) {
        returnService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPerm('sales:return:approve')")
    @OperationLog(module = "sales", action = "return:approve")
    public R<Void> approve(@PathVariable Long id) {
        returnService.approve(id);
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPerm('sales:return:approve')")
    @OperationLog(module = "sales", action = "return:reject")
    public R<Void> reject(@PathVariable Long id, @RequestParam(required = false) String reason) {
        returnService.reject(id, reason);
        return R.ok();
    }
}
