package com.magictech.rank;

import com.magictech.essence.Essence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * Where rank, rank-disguise and essences are stored.
 * Everything lives in the entity's persistent NBT, so it is saved with the world automatically.
 */
public final class RankData {
    public static final String K_RANK = "mtm_rank";
    public static final String K_DIS = "mtm_disguise";
    public static final String K_DIS_UNTIL = "mtm_disguise_until";
    public static final String K_ESS = "mtm_essences";

    /** Disguise codes: -2 = no disguise, -1 = hidden particles, 0+ = pretend to be that rank. */
    public static final int DIS_NONE = -2;
    public static final int DIS_HIDDEN = -1;

    private RankData() {}

    public static boolean hasRank(Entity e) {
        return e.getPersistentData().contains(K_RANK);
    }

    /** Players without a stored rank are Iron (the bottom of the player ladder). Unranked mobs return null. */
    @Nullable
    public static Rank getRank(Entity e) {
        CompoundTag t = e.getPersistentData();
        if (t.contains(K_RANK)) return Rank.byIndex(t.getInt(K_RANK));
        return e instanceof Player ? Rank.IRON : null;
    }

    public static void putRank(Entity e, Rank r) {
        e.getPersistentData().putInt(K_RANK, r.ordinal());
    }

    // ---------------------------------------------------------------- disguise

    public static int getDisguiseCode(Entity e) {
        CompoundTag t = e.getPersistentData();
        if (!t.contains(K_DIS)) return DIS_NONE;
        long until = t.getLong(K_DIS_UNTIL);
        if (until > 0 && e.level().getGameTime() >= until) {
            t.remove(K_DIS);
            t.remove(K_DIS_UNTIL);
            return DIS_NONE;
        }
        return t.getInt(K_DIS);
    }

    /** durationTicks <= 0 means "until removed". */
    public static void setDisguise(Entity e, int code, int durationTicks) {
        CompoundTag t = e.getPersistentData();
        if (code == DIS_NONE) {
            t.remove(K_DIS);
            t.remove(K_DIS_UNTIL);
            return;
        }
        t.putInt(K_DIS, code);
        t.putLong(K_DIS_UNTIL, durationTicks > 0 ? e.level().getGameTime() + durationTicks : 0L);
    }

    /** The rank other beings SEE. Null means the particles are hidden. */
    @Nullable
    public static Rank displayedRank(Entity e) {
        int code = getDisguiseCode(e);
        if (code == DIS_HIDDEN) return null;
        if (code >= 0) return Rank.byIndex(code);
        return getRank(e);
    }

    // ---------------------------------------------------------------- essences

    public static int getEssenceMask(Entity e) {
        return e.getPersistentData().getInt(K_ESS);
    }

    public static boolean hasEssence(Entity e, Essence essence) {
        return (getEssenceMask(e) & (1 << essence.ordinal())) != 0;
    }

    public static void addEssence(Entity e, Essence essence) {
        e.getPersistentData().putInt(K_ESS, getEssenceMask(e) | (1 << essence.ordinal()));
    }

    /** A player can absorb (attune to) at most this many essences. */
    public static final int MAX_ATTUNED = 4;

    public static int attunedCount(Entity e) {
        return Integer.bitCount(getEssenceMask(e));
    }

    public static void clearEssences(Entity e) {
        e.getPersistentData().remove(K_ESS);
    }
}
