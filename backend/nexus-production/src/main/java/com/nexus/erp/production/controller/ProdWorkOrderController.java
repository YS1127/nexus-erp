package com.nexus.erp.production.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.production.dto.ExceptionReportRequest;
import com.nexus.erp.production.dto.ProcessLogRequest;
import com.nexus.erp.production.dto.QcInspectRequest;
import com.nexus.erp.production.dto.WorkOrderDetailVO;
import com.nexus.erp.production.dto.WorkOrderReleaseRequest;
import com.nexus.erp.production.entity.ProdWorkOrder;
import com.nexus.erp.production.service.ProdWorkOrderService;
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
@RequestMapping("/api/v1/production/work-orders")
@RequiredArgsConstructor
public class ProdWorkOrderController {

    private final ProdWorkOrderService workOrderService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('production:wo:view')")
    public R<PageResult<ProdWorkOrder>> page(@Valid PageQuery query,
                                             @RequestParam(required = false) Long planId,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String keyword) {
        return R.ok(workOrderService.page(query, planId, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('production:wo:view')")
    public R<WorkOrderDetailVO> detail(@PathVariable Long id) {
        return R.ok(workOrderService.detail(id));
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:release")
    public R<Void> release(@PathVariable Long id,
                           @RequestBody(required = false) WorkOrderReleaseRequest request) {
        workOrderService.release(id, request);
        return R.ok();
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:start-pick")
    public R<Void> startAndPick(@PathVariable Long id) {
        workOrderService.startAndPickMaterials(id);
        return R.ok();
    }

    @PostMapping("/{id}/process-logs")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:process-log")
    public R<Long> logProcess(@PathVariable Long id, @Valid @RequestBody ProcessLogRequest request) {
        return R.ok(workOrderService.logProcess(id, request));
    }

    @PostMapping("/{id}/exceptions")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:report-exception")
    public R<Long> reportException(@PathVariable Long id, @Valid @RequestBody ExceptionReportRequest request) {
        return R.ok(workOrderService.reportException(id, request));
    }

    @PostMapping("/{id}/exceptions/{exceptionId}/resolve")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:resolve-exception")
    public R<Void> resolveException(@PathVariable Long id,
                                    @PathVariable Long exceptionId,
                                    @RequestParam(required = false) String resolutionNote) {
        workOrderService.resolveException(id, exceptionId, resolutionNote);
        return R.ok();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:complete")
    public R<Void> reportComplete(@PathVariable Long id) {
        workOrderService.reportComplete(id);
        return R.ok();
    }

    @PostMapping("/{id}/qc")
    @PreAuthorize("@ss.hasPerm('production:wo:qc')")
    @OperationLog(module = "production", action = "wo:qc-inspect")
    public R<Long> qcInspect(@PathVariable Long id, @Valid @RequestBody QcInspectRequest request) {
        return R.ok(workOrderService.qcInspect(id, request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPerm('production:wo:execute')")
    @OperationLog(module = "production", action = "wo:cancel")
    public R<Void> cancel(@PathVariable Long id) {
        workOrderService.cancel(id);
        return R.ok();
    }
}
