package com.nexus.erp.common.redis;

import com.nexus.erp.common.context.TenantContext;

public final class RedisKeyBuilder {

    private static final String PREFIX = "nexus";

    private RedisKeyBuilder() {
    }

    /**
     * Format: nexus:{tenantId}:{module}:{biz}:{key}
     */
    public static String build(Long tenantId, String module, String biz, String key) {
        long tid = tenantId != null ? tenantId : 0L;
        return PREFIX + ":" + tid + ":" + module + ":" + biz + ":" + key;
    }

    public static String build(String module, String biz, String key) {
        return build(TenantContext.getTenantId(), module, biz, key);
    }
}
