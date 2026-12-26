package com.nexus.erp.common.context;

public final class UserContext {

    private static final ThreadLocal<LoginUser> CURRENT_USER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        CURRENT_USER.set(user);
    }

    public static LoginUser get() {
        return CURRENT_USER.get();
    }

    public static Long getUserId() {
        LoginUser user = CURRENT_USER.get();
        return user != null ? user.getUserId() : null;
    }

    public static Long getTenantId() {
        LoginUser user = CURRENT_USER.get();
        return user != null ? user.getTenantId() : TenantContext.getTenantId();
    }

    public static Long getDeptId() {
        LoginUser user = CURRENT_USER.get();
        return user != null ? user.getDeptId() : null;
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
