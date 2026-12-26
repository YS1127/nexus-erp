package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.WorkshopSaveRequest;
import com.nexus.erp.system.entity.MdWorkshop;
import com.nexus.erp.system.service.MdWorkshopService;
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
@RequestMapping("/api/v1/system/workshops")
@RequiredArgsConstructor
public class MdWorkshopController {

    private final MdWorkshopService workshopService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('master:workshop:view')")
    public R<PageResult<MdWorkshop>> page(@Valid PageQuery query,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String status) {
        return R.ok(workshopService.page(query, keyword, status));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('master:workshop:view')")
    public R<List<MdWorkshop>> options() {
        return R.ok(workshopService.listActive());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('master:workshop:create')")
    @OperationLog(module = "master", action = "workshop:create")
    public R<Long> create(@Valid @RequestBody WorkshopSaveRequest request) {
        return R.ok(workshopService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:workshop:update')")
    @OperationLog(module = "master", action = "workshop:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody WorkshopSaveRequest request) {
        workshopService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:workshop:delete')")
    @OperationLog(module = "master", action = "workshop:delete")
    public R<Void> delete(@PathVariable Long id) {
        workshopService.delete(id);
        return R.ok();
    }
}
