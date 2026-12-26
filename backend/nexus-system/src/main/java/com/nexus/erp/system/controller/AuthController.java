package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.R;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.system.dto.LoginRequest;
import com.nexus.erp.system.dto.LoginResponse;
import com.nexus.erp.system.dto.PasswordChangeRequest;
import com.nexus.erp.system.dto.TenantOptionVO;
import com.nexus.erp.system.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/tenants")
    public R<List<TenantOptionVO>> tenants() {
        return R.ok(authService.listActiveTenants());
    }

    @PostMapping("/login")
    public R<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return R.ok(authService.login(request));
    }

    @GetMapping("/me")
    public R<LoginUser> me() {
        return R.ok(authService.currentUser());
    }

    @PutMapping("/change-password")
    public R<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(request.getOldPassword(), request.getNewPassword());
        return R.ok();
    }

    @PostMapping("/logout")
    public R<Void> logout() {
        return R.ok();
    }
}
