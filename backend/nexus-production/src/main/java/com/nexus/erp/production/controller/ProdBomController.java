package com.nexus.erp.production.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.production.dto.BomDetailVO;
import com.nexus.erp.production.dto.BomSaveRequest;
import com.nexus.erp.production.dto.BomTreeNodeVO;
import com.nexus.erp.production.entity.ProdBom;
import com.nexus.erp.production.service.ProdBomService;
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

@RestController
@RequestMapping("/api/v1/production/boms")
@RequiredArgsConstructor
public class ProdBomController {

    private final ProdBomService bomService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('production:bom:view')")
    public R<PageResult<ProdBom>> page(@Valid PageQuery query,
                                       @RequestParam(required = false) Long productItemId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String status) {
        return R.ok(bomService.page(query, productItemId, keyword, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('production:bom:view')")
    public R<BomDetailVO> detail(@PathVariable Long id) {
        return R.ok(bomService.detail(id));
    }

    @GetMapping("/tree/{productItemId}")
    @PreAuthorize("@ss.hasPerm('production:bom:view')")
    public R<BomTreeNodeVO> tree(@PathVariable Long productItemId) {
        return R.ok(bomService.buildTree(productItemId));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('production:bom:create')")
    @OperationLog(module = "production", action = "bom:create")
    public R<Long> create(@Valid @RequestBody BomSaveRequest request) {
        return R.ok(bomService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('production:bom:update')")
    @OperationLog(module = "production", action = "bom:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody BomSaveRequest request) {
        bomService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('production:bom:delete')")
    @OperationLog(module = "production", action = "bom:delete")
    public R<Void> delete(@PathVariable Long id) {
        bomService.delete(id);
        return R.ok();
    }
}
