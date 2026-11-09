package com.autoservice.diagnostics.model;

public enum PartsStatus {
    NOT_REQUIRED,
    PENDING,
    RESERVED,
    MISSING;

    public boolean allowsRepair() {
        return this == NOT_REQUIRED || this == RESERVED;
    }
}
