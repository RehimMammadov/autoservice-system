package com.autoservice.common.model;

public enum FuelType {
    PETROL,
    DIESEL,
    HYBRID,
    ELECTRIC;

    public boolean hasCombustionEngine() {
        return this != ELECTRIC;
    }
}
