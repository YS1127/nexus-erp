package com.nexus.erp.production.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.production.dto.MrpResultVO;
import com.nexus.erp.production.dto.PlanDetailVO;
import com.nexus.erp.production.dto.PlanSaveRequest;
import com.nexus.erp.production.entity.ProdPlan;
import com.nexus.erp.production.service.ProdPlanService;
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
@RequestMapping("/api/v1/production/plans")
@RequiredArgsConstructor
public class ProdPlanController {

    private final ProdPlanService planService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('production:plan:view')")
    public R<PageResult<ProdPlan>> page(@Valid PageQuery query,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String keyword) {
        return R.ok(planService.page(query, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('production:plan:view')")
    public R<PlanDetailVO> detail(@PathVariable Long id) {
        return R.ok(planService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('production:plan:create')")
    @OperationLog(module = "production", action = "plan:create")
    public R<Long> create(@Valid @RequestBody PlanSaveRequest request) {
        return R.ok(planService.create(request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPerm('production:plan:create')")
    @OperationLog(module = "production", action = "plan:submit")
    public R<Void> submit(@PathVariable Long id) {
        planService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPerm('production:plan:approve')")
    @OperationLog(module = "production", action = "plan:approve")
    public R<Void> approve(@PathVariable Long id) {
        planService.approve(id);
        return R.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPerm('production:plan:approve')")
    @OperationLog(module = "production", action = "plan:reject")
    public R<Void> reject(@PathVariable Long id, @RequestParam(required = false) String remark) {
        planService.reject(id, remark);
        return R.ok();
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("@ss.hasPerm('production:plan:release')")
    @OperationLog(module = "production", action = "plan:release-mrp")
    public R<MrpResultVO> releaseAndRunMrp(@PathVariable Long id) {
        return R.ok(planService.releaseAndRunMrp(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPerm('production:plan:create')")
    @OperationLog(module = "production", action = "plan:cancel")
    public R<Void> cancel(@PathVariable Long id) {
        planService.cancel(id);
        return R.ok();
    }
}
