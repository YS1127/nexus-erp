package com.nexus.erp.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    SUCCESS(0, "OK"),

    // 400xx: Client / Business Validation
    BAD_REQUEST(40000, "Bad request"),
    VALIDATION_ERROR(40001, "Validation failed"),
    INVALID_STATUS_TRANSITION(40002, "Invalid status transition"),
    BOM_CYCLE_DETECTED(40003, "BOM cycle detected"),
    RESOURCE_NOT_FOUND(40004, "Resource not found"),

    // 401xx: Authentication
    UNAUTHORIZED(40100, "Unauthorized"),
    TOKEN_EXPIRED(40101, "Token expired"),
    TOKEN_INVALID(40102, "Invalid token"),
    INVALID_CREDENTIALS(40103, "Invalid username or password"),

    // 403xx: Authorization & Tenant
    FORBIDDEN(40300, "Access denied"),
    TENANT_UNAVAILABLE(40301, "Tenant is suspended or expired"),
    DATA_SCOPE_DENIED(40302, "Data scope access denied"),

    // 409xx: Conflict / Concurrency / Idempotency
    CONFLICT(40900, "Resource conflict"),
    INSUFFICIENT_STOCK(40901, "Insufficient available stock"),
    OPTIMISTIC_LOCK_CONFLICT(40902, "Concurrent modification conflict, please retry"),
    DUPLICATE_RESOURCE(40903, "Resource already exists"),

    // 500xx: System
    INTERNAL_ERROR(50000, "Internal server error"),
    LOCK_ACQUIRE_FAILED(50001, "Failed to acquire distributed lock");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
