package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.R;
import com.nexus.erp.system.entity.SysPermission;
import com.nexus.erp.system.service.SysPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/system/permissions")
@RequiredArgsConstructor
public class SysPermissionController {

    private final SysPermissionService permissionService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:role:view')")
    public R<List<SysPermission>> list() {
        return R.ok(permissionService.listAll());
    }
}
