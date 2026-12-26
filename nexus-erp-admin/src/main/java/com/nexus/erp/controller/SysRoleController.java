package com.nexus.erp.controller;

import com.nexus.erp.common.result.Result;
import com.nexus.erp.system.dto.AssignPermissionsRequest;
import com.nexus.erp.system.dto.CreateRoleRequest;
import com.nexus.erp.system.entity.SysRole;
import com.nexus.erp.system.service.SysRoleService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/system/roles")
public class SysRoleController {
    private final SysRoleService roleService;

    public SysRoleController(SysRoleService roleService) {
        this.roleService = roleService;
    }

    @PostMapping
    public Result<Long> createRole(@RequestBody @Valid CreateRoleRequest request) {
        return Result.success(roleService.createRole(request));
    }

    @GetMapping("/{id}")
    public Result<SysRole> getRole(@PathVariable Long id) {
        return Result.success(roleService.getRoleById(id));
    }

    @GetMapping
    public Result<List<SysRole>> listRoles() {
        return Result.success(roleService.listRoles());
    }

    @PutMapping("/{id}/permissions")
    public Result<Void> assignPermissions(@PathVariable Long id,
                                          @RequestBody @Valid AssignPermissionsRequest request) {
        roleService.assignPermissions(id, request.permissionIds());
        return Result.success();
    }
}
