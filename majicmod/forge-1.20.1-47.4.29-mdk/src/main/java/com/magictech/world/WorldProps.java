package com.magictech.world;

import com.magictech.rank.Rank;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * World Potential and World Magic Level (design doc, part 1, section 2).
 * Rolled once from the world seed, saved with the world, never rerolled.
 *
 * TRAILER PLACEHOLDERS (the design doc leaves these open):
 *  - Potential is 1 to 6 and maps to the highest monster rank that can naturally spawn.
 *  - Magic Level is 1 to 5.
 *  - The weights and the seed mixing are made up.
 */
public class WorldProps extends SavedData {
    private static final String NAME = "magictech_world";

    private static final int[] POTENTIAL_WEIGHTS = {12, 22, 28, 22, 13, 3};
    private static final int[] MAGIC_WEIGHTS = {15, 25, 30, 20, 10};

    private int potential;
    private int magic;

    private WorldProps(int potential, int magic) {
        this.potential = potential;
        this.magic = magic;
    }

    public static WorldProps get(ServerLevel anyLevel) {
        ServerLevel overworld = anyLevel.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                WorldProps::load, () -> create(overworld.getSeed()), NAME);
    }

    private static WorldProps create(long seed) {
        RandomSource rnd = RandomSource.create(seed * 0x9E3779B97F4A7C15L + 0x7A11E5L);
        WorldProps w = new WorldProps(pick(rnd, POTENTIAL_WEIGHTS) + 1, pick(rnd, MAGIC_WEIGHTS) + 1);
        w.setDirty();
        return w;
    }

    private static int pick(RandomSource rnd, int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        int roll = rnd.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) return i;
        }
        return weights.length - 1;
    }

    public static WorldProps load(CompoundTag tag) {
        return new WorldProps(Mth.clamp(tag.getInt("potential"), 1, 6), Mth.clamp(tag.getInt("magic"), 1, 5));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("potential", potential);
        tag.putInt("magic", magic);
        return tag;
    }

    public int potential() {
        return potential;
    }

    public int magic() {
        return magic;
    }

    public void setPotential(int value) {
        potential = Mth.clamp(value, 1, 6);
        setDirty();
    }

    public void setMagic(int value) {
        magic = Mth.clamp(value, 1, 5);
        setDirty();
    }

    /** Highest monster rank that normally spawns in this world. Potential 1 = Iron ... 6 = Transcendent. */
    public Rank ceiling() {
        return Rank.byIndex(potential);
    }

    /** Mana a Mana Accumulator collects per second: higher World Magic Level means faster. */
    public int manaPerSecond() {
        return magic * 2;
    }
}
