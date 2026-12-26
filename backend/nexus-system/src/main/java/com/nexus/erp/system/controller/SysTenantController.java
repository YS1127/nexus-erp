package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.TenantSaveRequest;
import com.nexus.erp.system.entity.SysTenant;
import com.nexus.erp.system.service.SysTenantService;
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

@RestController
@RequestMapping("/api/v1/system/tenants")
@RequiredArgsConstructor
public class SysTenantController {

    private final SysTenantService tenantService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:tenant:view')")
    public R<PageResult<SysTenant>> page(@Valid PageQuery query,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String status) {
        return R.ok(tenantService.page(query, keyword, status));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:tenant:create')")
    @OperationLog(module = "system", action = "tenant:create")
    public R<Long> create(@Valid @RequestBody TenantSaveRequest request) {
        return R.ok(tenantService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:tenant:update')")
    @OperationLog(module = "system", action = "tenant:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody TenantSaveRequest request) {
        tenantService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:tenant:delete')")
    @OperationLog(module = "system", action = "tenant:delete")
    public R<Void> delete(@PathVariable Long id) {
        tenantService.delete(id);
        return R.ok();
    }
}
