package com.autoservice.diagnostics.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum InspectionStatus {
    IN_PROGRESS,
    COMPLETED,
    CLOSED,
    CANCELLED;

    public static final Set<InspectionStatus> FINISHED = Collections.unmodifiableSet(EnumSet.of(CLOSED, CANCELLED));

    public boolean isFinished() {
        return FINISHED.contains(this);
    }
}
