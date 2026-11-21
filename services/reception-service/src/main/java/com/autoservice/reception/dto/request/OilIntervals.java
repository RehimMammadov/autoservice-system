package com.autoservice.reception.dto.request;

import java.util.Set;

public final class OilIntervals {

    public static final Set<Integer> SUPPORTED = Set.of(5000, 7500, 10000);

    private OilIntervals() {
    }
}
