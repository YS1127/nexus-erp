package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.RoleSaveRequest;
import com.nexus.erp.system.entity.SysRole;
import com.nexus.erp.system.service.SysRoleService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:role:view')")
    public R<List<SysRole>> list() {
        return R.ok(roleService.listAll());
    }

    @GetMapping("/{id}/permissions")
    @PreAuthorize("@ss.hasPerm('system:role:view')")
    public R<List<Long>> permissionIds(@PathVariable Long id) {
        return R.ok(roleService.listPermissionIds(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:role:create')")
    @OperationLog(module = "system", action = "role:create")
    public R<Long> create(@Valid @RequestBody RoleSaveRequest request) {
        return R.ok(roleService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:role:update')")
    @OperationLog(module = "system", action = "role:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest request) {
        roleService.update(id, request);
        return R.ok();
    }

    @PutMapping("/{id}/permissions")
    @PreAuthorize("@ss.hasPerm('system:role:update')")
    @OperationLog(module = "system", action = "role:assign-permissions")
    public R<Void> assignPermissions(@PathVariable Long id, @RequestBody List<Long> permissionIds) {
        roleService.assignPermissions(id, permissionIds);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:role:delete')")
    @OperationLog(module = "system", action = "role:delete")
    public R<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return R.ok();
    }
}
