
package com.nexus.erp.controller;

import com.nexus.erp.common.result.Result;
import com.nexus.erp.system.dto.AssignUserRolesRequest;
import com.nexus.erp.system.service.SysUserRoleService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/system/users")
public class SysUserRoleController {

    private final SysUserRoleService userRoleService;

    public SysUserRoleController(SysUserRoleService userRoleService) {
        this.userRoleService = userRoleService;
    }

    @PutMapping("/{id}/roles")
    public Result<Void> assignRoles(
            @PathVariable Long id,
            @Valid @RequestBody AssignUserRolesRequest request) {
        userRoleService.assignRoles(id, request.roleIds());
        return Result.success();
    }

    @GetMapping("/{id}/roles")
    public Result<List<Long>> getRoleIds(@PathVariable Long id) {
        return Result.success(userRoleService.getRoleIdsByUserId(id));
    }
}
