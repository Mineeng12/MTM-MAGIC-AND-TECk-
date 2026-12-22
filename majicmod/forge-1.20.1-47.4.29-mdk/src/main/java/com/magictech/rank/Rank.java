package com.magictech.rank;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import com.magictech.util.Fx;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Rank ladder from the design doc: Iron, Bronze, Silver, Gold, Diamond, Transcendent.
 * INFERER sits below Iron and is for monsters only (spelling kept exactly as in the design doc).
 *
 * The colours are TRAILER PLACEHOLDERS: the doc only fixes "Bronze = bronze-brown".
 */
public enum Rank {
    INFERER("Inferer", 0x6E6A73, false),
    IRON("Iron", 0xB8C0C8, true),
    BRONZE("Bronze", 0xC07A2C, true),
    SILVER("Silver", 0xEAF1F7, true),
    GOLD("Gold", 0xFFC81E, true),
    DIAMOND("Diamond", 0x3DF2FF, true),
    TRANSCENDENT("Transcendent", 0xE070FF, true);

    public final String display;
    public final int rgb;
    public final boolean playerRank;

    Rank(String display, int rgb, boolean playerRank) {
        this.display = display;
        this.rgb = rgb;
        this.playerRank = playerRank;
    }

    /** Colour at a given game time. Transcendent cycles through the rainbow. */
    public int colorAt(long gameTime) {
        if (this == TRANSCENDENT) {
            return Mth.hsvToRgb((gameTime % 80L) / 80f, 0.55f, 1.0f);
        }
        return rgb;
    }

    public Component colored() {
        return Fx.colored(display, rgb);
    }

    public static Rank byIndex(int i) {
        Rank[] all = values();
        return all[Mth.clamp(i, 0, all.length - 1)];
    }

    @Nullable
    public static Rank byName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (Rank r : values()) {
            if (r.name().toLowerCase(Locale.ROOT).equals(n)) return r;
        }
        return null;
    }
}
