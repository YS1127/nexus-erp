package com.nexus.erp.security.auth;

import java.util.Set;

/**
 * Callback interface implemented by nexus-system to load a user's RBAC permission codes.
 */
@FunctionalInterface
public interface UserPermissionLoader {

    Set<String> loadPermissions(Long tenantId, Long userId);
}
