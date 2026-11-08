package com.autoservice.common.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum VisitStatus {
    WAITING_BAY,
    WAITING_INSPECTION,
    INSPECTED,
    WAITING_APPROVAL,
    WAITING_PARTS,
    IN_REPAIR,
    READY,
    RELEASED,
    REJECTED_BY_CLIENT,
    CANCELLED;

    public static final Set<VisitStatus> CLOSED = Collections.unmodifiableSet(EnumSet.of(RELEASED, CANCELLED));

    public boolean isClosed() {
        return CLOSED.contains(this);
    }
}
