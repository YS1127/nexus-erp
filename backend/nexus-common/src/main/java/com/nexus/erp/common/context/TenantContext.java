package com.nexus.erp.common.context;

import java.util.function.Supplier;

public final class TenantContext {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> IGNORE_TENANT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private TenantContext() {
    }

    public static void setTenantId(Long tenantId) {
        TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        return TENANT_ID.get();
    }

    public static void setIgnore(boolean ignore) {
        IGNORE_TENANT.set(ignore);
    }

    public static boolean isIgnored() {
        return Boolean.TRUE.equals(IGNORE_TENANT.get());
    }

    public static void clear() {
        TENANT_ID.remove();
        IGNORE_TENANT.remove();
    }

    public static <T> T runWithoutTenant(Supplier<T> supplier) {
        boolean previous = isIgnored();
        setIgnore(true);
        try {
            return supplier.get();
        } finally {
            setIgnore(previous);
        }
    }

    public static void runWithoutTenant(Runnable runnable) {
        runWithoutTenant(() -> {
            runnable.run();
            return null;
        });
    }

    public static <T> T runWithTenant(Long tenantId, Supplier<T> supplier) {
        Long previous = getTenantId();
        boolean previousIgnore = isIgnored();
        setTenantId(tenantId);
        setIgnore(false);
        try {
            return supplier.get();
        } finally {
            if (previous == null) {
                TENANT_ID.remove();
            } else {
                TENANT_ID.set(previous);
            }
            setIgnore(previousIgnore);
        }
    }
}
