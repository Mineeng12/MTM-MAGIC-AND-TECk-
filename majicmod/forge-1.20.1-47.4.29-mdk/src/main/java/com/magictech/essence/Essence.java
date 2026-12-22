package com.magictech.essence;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * The 30 essences in 6 categories from the design doc. Special = Void, Space, Time and all five Conceptual ones.
 *
 * Base weights are the doc's UNAPPROVED rarity proposal (Common 100 / Uncommon 35 / Rare 10 / Very rare 2 / Mythic 0.25),
 * kept exactly as proposed, including Growth in Mythic even though it is not Special. Colours are placeholders.
 */
public enum Essence {
    FIRE("Fire", Category.ELEMENTAL, false, 0xFF5A1F, 100),
    WATER("Water", Category.ELEMENTAL, false, 0x2E8BFF, 100),
    EARTH("Earth", Category.ELEMENTAL, false, 0x8B6B3E, 100),
    AIR("Air", Category.ELEMENTAL, false, 0xCFEFFF, 100),
    ICE("Ice", Category.ELEMENTAL, false, 0x9DEBFF, 35),
    LIGHTNING("Lightning", Category.ELEMENTAL, false, 0xFFF03A, 35),

    LIFE("Life", Category.NATURE, false, 0xFF7AA8, 100),
    PLANT("Plant", Category.NATURE, false, 0x3FBF3F, 100),
    BEAST("Beast", Category.NATURE, false, 0xC47A3A, 35),
    POISON("Poison", Category.NATURE, false, 0x8BD41F, 35),
    GROWTH("Growth", Category.NATURE, false, 0x7CE06A, 0.25),

    LIGHT("Light", Category.COSMIC, false, 0xFFF6B0, 35),
    SHADOW("Shadow", Category.COSMIC, false, 0x5A3F8A, 10),
    VOID("Void", Category.COSMIC, true, 0x7B4BC4, 2),
    SPACE("Space", Category.COSMIC, true, 0x6C5CE7, 2),
    TIME("Time", Category.COSMIC, true, 0xF0C419, 2),

    STRENGTH("Strength", Category.PHYSICAL, false, 0xD94A3D, 35),
    SPEED("Speed", Category.PHYSICAL, false, 0x5CE1E6, 10),
    ENDURANCE("Endurance", Category.PHYSICAL, false, 0x7F8C8D, 35),
    METAL("Metal", Category.PHYSICAL, false, 0xB0B7C0, 35),
    FORGE("Forge", Category.PHYSICAL, false, 0xFF8C1A, 10),

    SOUL("Soul", Category.SPIRITUAL, false, 0x4DD0E1, 10),
    SPIRIT("Spirit", Category.SPIRITUAL, false, 0xA7C7FF, 10),
    DEATH("Death", Category.SPIRITUAL, false, 0x8A8A8A, 10),
    MIND("Mind", Category.SPIRITUAL, false, 0xD28BFF, 10),
    BLOOD("Blood", Category.SPIRITUAL, false, 0xB3122A, 10),

    FATE("Fate", Category.CONCEPTUAL, true, 0xFFD6F5, 0.25),
    CHAOS("Chaos", Category.CONCEPTUAL, true, 0xFF3DDC, 2),
    ORDER("Order", Category.CONCEPTUAL, true, 0xE8E8FF, 2),
    CREATION("Creation", Category.CONCEPTUAL, true, 0xFFE066, 0.25),
    DESTRUCTION("Destruction", Category.CONCEPTUAL, true, 0xFF2A2A, 0.25);

    public enum Category {
        ELEMENTAL("Elemental"),
        NATURE("Nature"),
        COSMIC("Cosmic"),
        PHYSICAL("Physical"),
        SPIRITUAL("Spiritual"),
        CONCEPTUAL("Conceptual");

        public final String display;

        Category(String display) {
            this.display = display;
        }
    }

    public final String display;
    public final Category category;
    public final boolean special;
    public final int rgb;
    public final double baseWeight;

    Essence(String display, Category category, boolean special, int rgb, double baseWeight) {
        this.display = display;
        this.category = category;
        this.special = special;
        this.rgb = rgb;
        this.baseWeight = baseWeight;
    }

    @Nullable
    public static Essence byName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (Essence e : values()) {
            if (e.name().toLowerCase(Locale.ROOT).equals(n)) return e;
        }
        return null;
    }
}
