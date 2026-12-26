package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.ProductionLineSaveRequest;
import com.nexus.erp.system.entity.MdProductionLine;
import com.nexus.erp.system.service.MdProductionLineService;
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
@RequestMapping("/api/v1/system/production-lines")
@RequiredArgsConstructor
public class MdProductionLineController {

    private final MdProductionLineService lineService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('master:line:view')")
    public R<PageResult<MdProductionLine>> page(@Valid PageQuery query,
                                                @RequestParam(required = false) Long workshopId,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status) {
        return R.ok(lineService.page(query, workshopId, keyword, status));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('master:line:view')")
    public R<List<MdProductionLine>> options(@RequestParam(required = false) Long workshopId) {
        return R.ok(lineService.listByWorkshop(workshopId));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('master:line:create')")
    @OperationLog(module = "master", action = "line:create")
    public R<Long> create(@Valid @RequestBody ProductionLineSaveRequest request) {
        return R.ok(lineService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:line:update')")
    @OperationLog(module = "master", action = "line:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody ProductionLineSaveRequest request) {
        lineService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:line:delete')")
    @OperationLog(module = "master", action = "line:delete")
    public R<Void> delete(@PathVariable Long id) {
        lineService.delete(id);
        return R.ok();
    }
}
