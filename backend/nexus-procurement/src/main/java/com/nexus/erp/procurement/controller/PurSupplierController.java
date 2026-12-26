package com.nexus.erp.procurement.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.procurement.dto.SupplierSaveRequest;
import com.nexus.erp.procurement.entity.PurSupplier;
import com.nexus.erp.procurement.service.PurSupplierService;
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
@RequestMapping("/api/v1/procurement/suppliers")
@RequiredArgsConstructor
public class PurSupplierController {

    private final PurSupplierService supplierService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('procurement:supplier:view')")
    public R<PageResult<PurSupplier>> page(@Valid PageQuery query,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String status) {
        return R.ok(supplierService.page(query, keyword, status));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('procurement:supplier:view')")
    public R<List<PurSupplier>> options() {
        return R.ok(supplierService.options());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('procurement:supplier:create')")
    @OperationLog(module = "procurement", action = "supplier:create")
    public R<Long> create(@Valid @RequestBody SupplierSaveRequest request) {
        return R.ok(supplierService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('procurement:supplier:update')")
    @OperationLog(module = "procurement", action = "supplier:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody SupplierSaveRequest request) {
        supplierService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('procurement:supplier:delete')")
    @OperationLog(module = "procurement", action = "supplier:delete")
    public R<Void> delete(@PathVariable Long id) {
        supplierService.delete(id);
        return R.ok();
    }
}
