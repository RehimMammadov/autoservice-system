package com.autoservice.reception.model;

public enum MaintenanceStatus {
    DUE,
    DUE_SOON,
    NO_DATA,
    OK;

    public boolean remindable() {
        return this == DUE || this == DUE_SOON;
    }
}
