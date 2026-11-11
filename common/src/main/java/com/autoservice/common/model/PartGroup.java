package com.autoservice.common.model;

public enum PartGroup {
    ENGINE("Engine Parts"),
    FILTERS("Filters"),
    BRAKES("Brakes"),
    SUSPENSION_STEERING("Suspension & Steering"),
    TRANSMISSION_DRIVETRAIN("Transmission & Drivetrain"),
    ELECTRICAL("Electrical System"),
    COOLING("Cooling System"),
    FUEL("Fuel System"),
    EXHAUST("Exhaust System"),
    HEATING_AC("Heating & Air Conditioning"),
    LIGHTING("Lighting"),
    BODY("Body Parts"),
    WHEELS_TIRES("Wheels & Tires"),
    OILS_FLUIDS("Oils & Fluids"),
    OTHER("Other");

    private final String label;

    PartGroup(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
