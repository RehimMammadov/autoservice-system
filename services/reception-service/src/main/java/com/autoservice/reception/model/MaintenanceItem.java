package com.autoservice.reception.model;

import com.autoservice.common.model.FuelType;

import java.util.Arrays;
import java.util.Optional;

public enum MaintenanceItem {

    ENGINE_OIL("OIL_CHANGE", "Engine oil and filter", null, null, null, true),
    AIR_FILTER("AIR_FILTER", "Air filter", 20000, 15000, 12, true),
    CABIN_FILTER("CABIN_FILTER", "Cabin filter", 20000, 15000, 12, false),
    FUEL_FILTER("FUEL_FILTER", "Fuel filter", 60000, null, 36, true),
    ANTIFREEZE("COOLANT_CHANGE", "Antifreeze", 30000, null, 24, false),
    BRAKE_FLUID("BRAKE_FLUID_CHANGE", "Brake fluid", 40000, null, 36, false),
    GEARBOX_OIL("TRANSMISSION_FLUID", "Gearbox oil", 60000, null, null, false);

    public static final int DEFAULT_OIL_INTERVAL = 10000;
    public static final int DUE_SOON_SHARE_PERCENT = 10;
    public static final int DUE_SOON_MONTHS = 1;

    private final String workCode;
    private final String title;
    private final Integer intervalKm;
    private final Integer dueSoonKm;
    private final Integer intervalMonths;
    private final boolean combustionOnly;

    MaintenanceItem(String workCode, String title, Integer intervalKm, Integer dueSoonKm, Integer intervalMonths,
                    boolean combustionOnly) {
        this.workCode = workCode;
        this.title = title;
        this.intervalKm = intervalKm;
        this.dueSoonKm = dueSoonKm;
        this.intervalMonths = intervalMonths;
        this.combustionOnly = combustionOnly;
    }

    public static Optional<MaintenanceItem> byWorkCode(String code) {
        return Arrays.stream(values()).filter(item -> item.workCode.equals(code)).findFirst();
    }

    public boolean appliesTo(FuelType fuelType) {
        return !combustionOnly || fuelType == null || fuelType.hasCombustionEngine();
    }

    public boolean replacedEverySecondOilChange() {
        return this == AIR_FILTER || this == CABIN_FILTER;
    }

    public int intervalKm(int oilIntervalKm) {
        return this == ENGINE_OIL ? oilIntervalKm : intervalKm;
    }

    public int dueSoonKm(int oilIntervalKm) {
        int interval = intervalKm(oilIntervalKm);
        return dueSoonKm != null ? dueSoonKm : interval - interval * DUE_SOON_SHARE_PERCENT / 100;
    }

    public Integer intervalMonths() {
        return intervalMonths;
    }

    public String workCode() {
        return workCode;
    }

    public String title() {
        return title;
    }
}
