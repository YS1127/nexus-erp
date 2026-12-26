package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.PasswordResetRequest;
import com.nexus.erp.system.dto.UserSaveRequest;
import com.nexus.erp.system.dto.UserVO;
import com.nexus.erp.system.service.SysUserService;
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
@RequestMapping("/api/v1/system/users")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService userService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:user:view')")
    public R<PageResult<UserVO>> page(@Valid PageQuery query,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Long deptId) {
        return R.ok(userService.page(query, keyword, deptId));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:user:create')")
    @OperationLog(module = "system", action = "user:create")
    public R<Long> create(@Valid @RequestBody UserSaveRequest request) {
        return R.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:user:update')")
    @OperationLog(module = "system", action = "user:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveRequest request) {
        userService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:user:delete')")
    @OperationLog(module = "system", action = "user:delete")
    public R<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return R.ok();
    }

    @PutMapping("/{id}/reset-password")
    @PreAuthorize("@ss.hasPerm('system:user:update')")
    @OperationLog(module = "system", action = "user:reset-password")
    public R<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        userService.resetPassword(id, request.getNewPassword());
        return R.ok();
    }
}
