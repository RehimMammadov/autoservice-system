package com.autoservice.common.model;

public enum PartGroup {
    ENGINE("Engine Parts", Specialization.ENGINE),
    FILTERS("Filters", Specialization.ENGINE),
    BRAKES("Brakes", Specialization.SUSPENSION),
    SUSPENSION_STEERING("Suspension & Steering", Specialization.SUSPENSION),
    TRANSMISSION_DRIVETRAIN("Transmission & Drivetrain", Specialization.ENGINE),
    ELECTRICAL("Electrical System", Specialization.ELECTRICAL),
    COOLING("Cooling System", Specialization.ENGINE),
    FUEL("Fuel System", Specialization.ENGINE),
    EXHAUST("Exhaust System", Specialization.ENGINE),
    HEATING_AC("Heating & Air Conditioning", Specialization.ELECTRICAL),
    LIGHTING("Lighting", Specialization.ELECTRICAL),
    BODY("Body Parts", Specialization.BODY),
    WHEELS_TIRES("Wheels & Tires", Specialization.SUSPENSION),
    OILS_FLUIDS("Oils & Fluids", Specialization.ENGINE),
    OTHER("Other", Specialization.BODY);

    private final String label;
    private final Specialization specialization;

    PartGroup(String label, Specialization specialization) {
        this.label = label;
        this.specialization = specialization;
    }

    public Specialization specialization() {
        return specialization;
    }

    public String label() {
        return label;
    }
}
