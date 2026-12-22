package com.magictech.rune.logic;

/** The composed behaviours a rule can make. A rule that makes one of these tags gives that diagram its behaviour. */
public enum Behaviour {
    TRAP("trap"),
    DISGUISE("disguise"),
    HEALING("heal"),
    LAUNCH("launch"),
    ANOMALY("anomaly");

    public final String tag;

    Behaviour(String tag) {
        this.tag = tag;
    }

    public static Behaviour byTag(String tag) {
        for (Behaviour b : values()) {
            if (b.tag.equals(tag)) return b;
        }
        return null;
    }
}
