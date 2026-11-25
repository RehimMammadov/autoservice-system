package com.autoservice.common.model;

import static com.autoservice.common.model.PartGroup.BODY;
import static com.autoservice.common.model.PartGroup.BRAKES;
import static com.autoservice.common.model.PartGroup.COOLING;
import static com.autoservice.common.model.PartGroup.ENGINE;
import static com.autoservice.common.model.PartGroup.EXHAUST;
import static com.autoservice.common.model.PartGroup.FILTERS;
import static com.autoservice.common.model.PartGroup.FUEL;
import static com.autoservice.common.model.PartGroup.HEATING_AC;
import static com.autoservice.common.model.PartGroup.LIGHTING;
import static com.autoservice.common.model.PartGroup.OILS_FLUIDS;
import static com.autoservice.common.model.PartGroup.SUSPENSION_STEERING;
import static com.autoservice.common.model.PartGroup.TRANSMISSION_DRIVETRAIN;
import static com.autoservice.common.model.PartGroup.WHEELS_TIRES;

public enum PartCategory {
    PISTONS_RINGS(ENGINE, "Pistons & Rings"),
    CYLINDER_HEADS_GASKETS(ENGINE, "Cylinder Heads & Gaskets"),
    CAMSHAFTS_CRANKSHAFTS(ENGINE, "Camshafts & Crankshafts"),
    TIMING_KITS(ENGINE, "Timing Belts, Chains & Kits"),
    SERPENTINE_BELTS(ENGINE, "Serpentine / Poly V-Belts"),
    V_BELTS(ENGINE, "V-Belts"),
    BELT_TENSIONERS_PULLEYS(ENGINE, "Belt Tensioners & Idler Pulleys"),
    CRANKSHAFT_PULLEYS(ENGINE, "Crankshaft Pulleys"),
    VALVES_COVERS(ENGINE, "Valves & Valve Covers"),
    ENGINE_MOUNTS(ENGINE, "Engine Mounts"),
    OIL_PUMPS_PANS(ENGINE, "Oil Pumps & Oil Pans"),
    TURBOCHARGERS(ENGINE, "Turbochargers & Superchargers"),

    OIL_FILTER(FILTERS, "Oil Filters"),
    AIR_FILTER(FILTERS, "Air Filters"),
    CABIN_FILTER(FILTERS, "Cabin Air Filters"),
    FUEL_FILTER(FILTERS, "Fuel Filters"),
    TRANSMISSION_FILTER(FILTERS, "Transmission Filters"),

    BRAKE_PADS(BRAKES, "Brake Pads"),
    BRAKE_DISCS(BRAKES, "Brake Discs / Rotors"),
    BRAKE_DRUMS_SHOES(BRAKES, "Brake Drums & Shoes"),
    BRAKE_CALIPERS(BRAKES, "Brake Calipers"),
    BRAKE_HOSES_LINES(BRAKES, "Brake Hoses & Lines"),
    MASTER_CYLINDERS(BRAKES, "Master Cylinders"),
    ABS_SENSORS(BRAKES, "ABS Sensors"),
    BRAKE_FLUID(BRAKES, "Brake Fluid"),

    SHOCK_ABSORBERS(SUSPENSION_STEERING, "Shock Absorbers & Struts"),
    SPRINGS(SUSPENSION_STEERING, "Coil Springs & Leaf Springs"),
    CONTROL_ARMS_BUSHINGS(SUSPENSION_STEERING, "Control Arms & Bushings"),
    BALL_JOINTS(SUSPENSION_STEERING, "Ball Joints"),
    TIE_ROD_ENDS(SUSPENSION_STEERING, "Tie Rod Ends"),
    STABILIZER_LINKS(SUSPENSION_STEERING, "Stabilizer Links & Sway Bars"),
    STEERING_RACKS_PUMPS(SUSPENSION_STEERING, "Steering Racks & Pumps"),
    WHEEL_BEARINGS_HUBS(SUSPENSION_STEERING, "Wheel Bearings & Hubs"),

    CLUTCH_KITS(TRANSMISSION_DRIVETRAIN, "Clutch Kits"),
    FLYWHEELS(TRANSMISSION_DRIVETRAIN, "Flywheels"),
    GEARBOX_PARTS(TRANSMISSION_DRIVETRAIN, "Gearbox Parts"),
    CV_JOINTS_AXLES(TRANSMISSION_DRIVETRAIN, "CV Joints & Axles"),
    DRIVE_SHAFTS(TRANSMISSION_DRIVETRAIN, "Drive Shafts"),
    DIFFERENTIALS(TRANSMISSION_DRIVETRAIN, "Differentials"),
    TRANSMISSION_MOUNTS(TRANSMISSION_DRIVETRAIN, "Transmission Mounts"),

    BATTERIES(PartGroup.ELECTRICAL, "Batteries"),
    ALTERNATORS(PartGroup.ELECTRICAL, "Alternators"),
    STARTERS(PartGroup.ELECTRICAL, "Starters"),
    SPARK_PLUG(PartGroup.ELECTRICAL, "Spark Plugs"),
    IGNITION_COILS(PartGroup.ELECTRICAL, "Ignition Coils"),
    SENSORS(PartGroup.ELECTRICAL, "Sensors (O2, MAF, Crankshaft, Camshaft)"),
    FUSES_RELAYS(PartGroup.ELECTRICAL, "Fuses & Relays"),
    WIRING_CONNECTORS(PartGroup.ELECTRICAL, "Wiring & Connectors"),

    RADIATORS(COOLING, "Radiators"),
    WATER_PUMPS(COOLING, "Water Pumps"),
    THERMOSTATS(COOLING, "Thermostats"),
    COOLING_FANS(COOLING, "Cooling Fans"),
    RADIATOR_HOSES(COOLING, "Radiator Hoses"),
    HEATER_HOSES(COOLING, "Heater Hoses"),
    VACUUM_HOSES(COOLING, "Vacuum Hoses"),
    TURBO_INTERCOOLER_HOSES(COOLING, "Turbo / Intercooler Hoses"),
    COOLANT(COOLING, "Coolant / Antifreeze"),
    EXPANSION_TANKS(COOLING, "Expansion Tanks"),

    FUEL_PUMPS(FUEL, "Fuel Pumps"),
    FUEL_INJECTORS(FUEL, "Fuel Injectors"),
    FUEL_TANKS_CAPS(FUEL, "Fuel Tanks & Caps"),
    THROTTLE_BODIES(FUEL, "Throttle Bodies"),
    FUEL_PRESSURE_REGULATORS(FUEL, "Fuel Pressure Regulators"),

    MUFFLERS(EXHAUST, "Mufflers"),
    CATALYTIC_CONVERTERS(EXHAUST, "Catalytic Converters"),
    EXHAUST_PIPES(EXHAUST, "Exhaust Pipes"),
    EXHAUST_MANIFOLDS(EXHAUST, "Exhaust Manifolds"),
    DPF_FILTERS(EXHAUST, "DPF Filters"),
    EXHAUST_GASKETS_CLAMPS(EXHAUST, "Exhaust Gaskets & Clamps"),

    AC_COMPRESSORS(HEATING_AC, "AC Compressors"),
    CONDENSERS(HEATING_AC, "Condensers"),
    EVAPORATORS(HEATING_AC, "Evaporators"),
    HEATER_CORES(HEATING_AC, "Heater Cores"),
    BLOWER_MOTORS(HEATING_AC, "Blower Motors"),
    AC_HOSES_REFRIGERANT(HEATING_AC, "AC Hoses & Refrigerant"),

    HEADLIGHTS(LIGHTING, "Headlights"),
    TAIL_LIGHTS(LIGHTING, "Tail Lights"),
    FOG_LIGHTS(LIGHTING, "Fog Lights"),
    TURN_SIGNALS(LIGHTING, "Turn Signals"),
    BULBS(LIGHTING, "Bulbs (Halogen, LED, Xenon)"),

    BUMPERS(BODY, "Bumpers"),
    HOODS_FENDERS(BODY, "Hoods & Fenders"),
    DOORS_HANDLES(BODY, "Doors & Door Handles"),
    SIDE_MIRRORS(BODY, "Side Mirrors"),
    GRILLES(BODY, "Grilles"),
    WINDSHIELDS_WINDOWS(BODY, "Windshields & Windows"),
    WIPERS_WASHERS(BODY, "Wipers & Washer Parts"),

    TIRES(WHEELS_TIRES, "Tires (Summer, Winter, All-Season)"),
    RIMS(WHEELS_TIRES, "Rims / Alloy Wheels"),
    WHEEL_NUTS_BOLTS(WHEELS_TIRES, "Wheel Nuts & Bolts"),
    HUBCAPS(WHEELS_TIRES, "Hubcaps"),
    TPMS_SENSORS(WHEELS_TIRES, "TPMS Sensors"),

    ENGINE_OIL(OILS_FLUIDS, "Engine Oil"),
    TRANSMISSION_FLUID(OILS_FLUIDS, "Transmission Fluid"),
    POWER_STEERING_FLUID(OILS_FLUIDS, "Power Steering Fluid"),
    WASHER_FLUID(OILS_FLUIDS, "Windshield Washer Fluid"),
    GREASES_LUBRICANTS(OILS_FLUIDS, "Greases & Lubricants"),

    OTHER(PartGroup.OTHER, "Other");

    private final PartGroup group;
    private final String label;

    PartCategory(PartGroup group, String label) {
        this.group = group;
        this.label = label;
    }

    public PartGroup group() {
        return group;
    }

    public String label() {
        return label;
    }
}
