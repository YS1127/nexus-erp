package com.nexus.erp.security.auth;

import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.UserContext;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * RBAC permission evaluator used in @PreAuthorize("@ss.hasPerm('module:resource:action')").
 */
@Component("ss")
public class PermissionService {

    public static final String SUPER_ADMIN_ROLE = "ADMIN";
    public static final String ALL_PERMISSION = "*:*:*";

    public boolean hasPerm(String permission) {
        LoginUser user = UserContext.get();
        if (user == null || permission == null || permission.isBlank()) {
            return false;
        }
        Set<String> roles = user.getRoles();
        if (roles != null && roles.contains(SUPER_ADMIN_ROLE)) {
            return true;
        }
        Set<String> permissions = user.getPermissions();
        if (permissions == null || permissions.isEmpty()) {
            return false;
        }
        return permissions.contains(ALL_PERMISSION) || permissions.contains(permission);
    }

    public boolean hasAnyPerm(String... permissions) {
        if (permissions == null || permissions.length == 0) {
            return false;
        }
        for (String perm : permissions) {
            if (hasPerm(perm)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasRole(String roleCode) {
        LoginUser user = UserContext.get();
        if (user == null || roleCode == null || roleCode.isBlank()) {
            return false;
        }
        Set<String> roles = user.getRoles();
        return roles != null && roles.contains(roleCode);
    }
}
