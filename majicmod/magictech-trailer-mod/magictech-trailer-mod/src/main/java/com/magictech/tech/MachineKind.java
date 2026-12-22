package com.magictech.tech;

/**
 * The ten tech machines. Every number, recipe and look here is a TRAILER PLACEHOLDER:
 * the design docs define no technology tiers, machines, energy units or recipes yet.
 *
 * The looks are inspired by GregTech (GT), Mekanism (MEK), Applied Energistics 2 (AE2) and Create.
 * The mechanics are invented.
 */
public enum MachineKind {
    //         id                    display               role                capacity output rate time look
    COMBUSTION_DYNAMO("combustion_dynamo", "Combustion Dynamo", Role.GENERATOR, 4000,  20, 0,  0,   Look.MEK),
    SOLAR_ARRAY("solar_array", "Solar Array", Role.GENERATOR, 2000, 8, 0, 0, Look.MEK),
    ESSENCE_REACTOR("essence_reactor", "Essence Reactor", Role.GENERATOR, 8000, 80, 0, 0, Look.AE2),
    ENERGY_CUBE("energy_cube", "Energy Cube", Role.STORAGE, 50000, 0, 0, 0, Look.MEK),
    MACERATOR("macerator", "Macerator", Role.PROCESSOR, 2000, 0, 12, 100, Look.GT),
    ELECTRIC_SMELTER("electric_smelter", "Electric Smelter", Role.PROCESSOR, 2000, 0, 8, 100, Look.GT),
    COMPRESSOR("compressor", "Compressor", Role.PROCESSOR, 2000, 0, 10, 100, Look.MEK),
    ALLOY_SMELTER("alloy_smelter", "Alloy Smelter", Role.PROCESSOR, 2000, 0, 16, 120, Look.GT),
    MIXER("mixer", "Mixer", Role.PROCESSOR, 2000, 0, 12, 80, Look.CREATE),
    INCINERATOR("incinerator", "Incinerator", Role.INCINERATOR, 1000, 0, 0, 0, Look.CREATE);

    public enum Role { GENERATOR, STORAGE, PROCESSOR, INCINERATOR }

    /** Only used to pick the texture set. */
    public enum Look { MEK, GT, AE2, CREATE }

    public final String id;
    public final String display;
    public final Role role;
    /** Energy buffer size. */
    public final int capacity;
    /** Generators: energy per tick while running. */
    public final int output;
    /** Processors: energy per tick while crafting. */
    public final int rate;
    /** Processors: ticks per craft at full power. */
    public final int time;
    public final Look look;

    MachineKind(String id, String display, Role role, int capacity, int output, int rate, int time, Look look) {
        this.id = id;
        this.display = display;
        this.role = role;
        this.capacity = capacity;
        this.output = output;
        this.rate = rate;
        this.time = time;
        this.look = look;
    }

    /** How many input slots this machine's screen shows (0, 1 or 2). */
    public int inputSlots() {
        switch (role) {
            case GENERATOR:
                return this == SOLAR_ARRAY ? 0 : 1;
            case PROCESSOR:
                return (this == ALLOY_SMELTER || this == MIXER) ? 2 : 1;
            case INCINERATOR:
                return 1;
            default:
                return 0;
        }
    }

    /** Processors have one output slot. */
    public boolean hasOutput() {
        return role == Role.PROCESSOR;
    }
}
