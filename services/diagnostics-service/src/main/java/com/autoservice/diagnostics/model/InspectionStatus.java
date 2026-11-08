package com.autoservice.diagnostics.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum InspectionStatus {
    IN_PROGRESS,
    COMPLETED,
    APPROVED,
    REJECTED,
    IN_REPAIR,
    REPAIRED,
    CLOSED,
    CANCELLED;

    public static final Set<InspectionStatus> FINISHED = Collections.unmodifiableSet(EnumSet.of(CLOSED, CANCELLED));

    public static final Set<InspectionStatus> NO_ACTIVE_WORK =
            Collections.unmodifiableSet(EnumSet.of(REJECTED, REPAIRED, CLOSED, CANCELLED));

    public boolean isFinished() {
        return FINISHED.contains(this);
    }
}
