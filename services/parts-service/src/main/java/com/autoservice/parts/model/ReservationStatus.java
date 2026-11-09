package com.autoservice.parts.model;

public enum ReservationStatus {
    RESERVED,
    WAITING_PARTS,
    RELEASED,
    CONSUMED;

    public boolean isClosed() {
        return this == RELEASED || this == CONSUMED;
    }
}
