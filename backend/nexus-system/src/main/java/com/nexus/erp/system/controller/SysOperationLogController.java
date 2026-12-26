package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.entity.SysOperationLog;
import com.nexus.erp.system.service.SysOperationLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system/operation-logs")
@RequiredArgsConstructor
public class SysOperationLogController {

    private final SysOperationLogService operationLogService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:log:view')")
    public R<PageResult<SysOperationLog>> page(@Valid PageQuery query,
                                               @RequestParam(required = false) String module,
                                               @RequestParam(required = false) String status) {
        return R.ok(operationLogService.page(query, module, status));
    }
}
