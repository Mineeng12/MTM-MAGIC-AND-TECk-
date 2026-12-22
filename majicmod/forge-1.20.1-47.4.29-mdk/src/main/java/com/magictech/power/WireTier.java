package com.magictech.power;

/**
 * Wire tiers. A power network is only as fast as its slowest wire.
 * The rates are TRAILER PLACEHOLDERS: the design docs define no energy units yet.
 */
public enum WireTier {
    COPPER("copper_wire", "Copper Wire", 32),
    STEEL("steel_wire", "Steel Wire", 128),
    ELECTRUM("electrum_wire", "Electrum Wire", 512);

    public final String id;
    public final String display;
    /** Energy per tick this wire can carry. */
    public final int rate;

    WireTier(String id, String display, int rate) {
        this.id = id;
        this.display = display;
        this.rate = rate;
    }
}
