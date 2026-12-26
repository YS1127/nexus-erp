package com.nexus.erp.common.context;

import lombok.Getter;

@Getter
public enum DataScopeEnum {

    ALL(1),
    DEPT_AND_SUB(2),
    DEPT_ONLY(3),
    SELF(4);

    /**
     * Smaller priority number means broader data visibility.
     */
    private final int priority;

    DataScopeEnum(int priority) {
        this.priority = priority;
    }

    public static DataScopeEnum broadest(DataScopeEnum a, DataScopeEnum b) {
        if (a == null) {
            return b == null ? SELF : b;
        }
        if (b == null) {
            return a;
        }
        return a.priority <= b.priority ? a : b;
    }

    public static DataScopeEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return SELF;
        }
        for (DataScopeEnum value : values()) {
            if (value.name().equalsIgnoreCase(code)) {
                return value;
            }
        }
        return SELF;
    }
}
