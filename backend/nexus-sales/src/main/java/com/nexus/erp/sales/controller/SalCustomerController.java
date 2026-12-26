package com.nexus.erp.sales.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.sales.dto.CustomerSaveRequest;
import com.nexus.erp.sales.entity.SalCustomer;
import com.nexus.erp.sales.service.SalCustomerService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/sales/customers")
@RequiredArgsConstructor
public class SalCustomerController {

    private final SalCustomerService customerService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:customer:view')")
    public R<PageResult<SalCustomer>> page(@Valid PageQuery query,
                                           @RequestParam(required = false) String region,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String status) {
        return R.ok(customerService.page(query, region, keyword, status));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('sales:customer:view')")
    public R<List<SalCustomer>> options() {
        return R.ok(customerService.options());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:customer:create')")
    @OperationLog(module = "sales", action = "customer:create")
    public R<Long> create(@Valid @RequestBody CustomerSaveRequest request) {
        return R.ok(customerService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:customer:update')")
    @OperationLog(module = "sales", action = "customer:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody CustomerSaveRequest request) {
        customerService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:customer:delete')")
    @OperationLog(module = "sales", action = "customer:delete")
    public R<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return R.ok();
    }
}
