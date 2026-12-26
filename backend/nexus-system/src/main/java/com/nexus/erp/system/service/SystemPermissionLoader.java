package com.nexus.erp.system.service;

import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.security.auth.UserPermissionLoader;
import com.nexus.erp.system.mapper.SysPermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SystemPermissionLoader implements UserPermissionLoader {

    private final SysPermissionMapper permissionMapper;

    @Override
    public Set<String> loadPermissions(Long tenantId, Long userId) {
        Set<String> perms = TenantContext.runWithoutTenant(
                () -> permissionMapper.selectPermCodesByUserId(tenantId, userId)
        );
        return perms != null ? perms : Collections.emptySet();
    }
}
