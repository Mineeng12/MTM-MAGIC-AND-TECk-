package com.magictech.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Method C from the design doc: weighted random pick where the environment only shifts the odds.
 * Any essence can show up anywhere. Uses the doc's ILLUSTRATIVE formula  W = base * 2^(S/10).
 *
 * Everything numeric here (scan radius 6, affinity points, sqrt diminishing returns capped at 16 of a block type,
 * the environment bonuses) is a TRAILER PLACEHOLDER. Block names are matched by simple text, so modded blocks
 * with matching words in their names are picked up too.
 */
public final class EssenceRoller {
    private static final int RADIUS = 6;

    private static final class Rule {
        final String needle;
        final Object[] pairs; // Essence, Integer, Essence, Integer ...

        Rule(String needle, Object[] pairs) {
            this.needle = needle;
            this.pairs = pairs;
        }
    }

    private static final List<Rule> RULES = new ArrayList<>();

    private static void r(String needle, Object... pairs) {
        RULES.add(new Rule(needle, pairs));
    }

    static {
        r("lava", Essence.FIRE, 3, Essence.FORGE, 1, Essence.DESTRUCTION, 1, Essence.WATER, -2, Essence.ICE, -2);
        r("magma", Essence.FIRE, 3, Essence.WATER, -1);
        r("fire", Essence.FIRE, 2, Essence.WATER, -1);
        r("netherrack", Essence.FIRE, 1);
        r("furnace", Essence.FIRE, 1, Essence.FORGE, 2);
        r("water", Essence.WATER, 3, Essence.FIRE, -2);
        r("kelp", Essence.WATER, 2);
        r("seagrass", Essence.WATER, 2);
        r("coral", Essence.WATER, 2);
        r("stone", Essence.EARTH, 1);
        r("deepslate", Essence.EARTH, 1, Essence.SHADOW, 1);
        r("dirt", Essence.EARTH, 1);
        r("gravel", Essence.EARTH, 1);
        r("ice", Essence.ICE, 3, Essence.FIRE, -2);
        r("snow", Essence.ICE, 2);
        r("copper", Essence.LIGHTNING, 2, Essence.METAL, 1);
        r("lightning_rod", Essence.LIGHTNING, 4);
        r("flower", Essence.LIFE, 2);
        r("grass", Essence.LIFE, 1);
        r("fern", Essence.LIFE, 1);
        r("leaves", Essence.PLANT, 1);
        r("log", Essence.PLANT, 1);
        r("vine", Essence.PLANT, 2);
        r("moss", Essence.PLANT, 2);
        r("mushroom", Essence.POISON, 2);
        r("wheat", Essence.GROWTH, 2);
        r("farmland", Essence.GROWTH, 2);
        r("carrots", Essence.GROWTH, 2);
        r("potatoes", Essence.GROWTH, 2);
        r("beetroots", Essence.GROWTH, 2);
        r("glowstone", Essence.LIGHT, 3);
        r("sea_lantern", Essence.LIGHT, 3);
        r("lantern", Essence.LIGHT, 1);
        r("soul_sand", Essence.SOUL, 3);
        r("soul_soil", Essence.SOUL, 3);
        r("soul_fire", Essence.SOUL, 3);
        r("soul_lantern", Essence.SPIRIT, 3);
        r("obsidian", Essence.ENDURANCE, 2);
        r("bedrock", Essence.ENDURANCE, 3);
        r("iron", Essence.METAL, 1);
        r("gold", Essence.METAL, 1);
        r("raw_", Essence.METAL, 1);
        r("anvil", Essence.FORGE, 2, Essence.STRENGTH, 1);
        r("bone", Essence.DEATH, 2);
        r("skull", Essence.DEATH, 2);
        r("enchanting_table", Essence.MIND, 3);
        r("bookshelf", Essence.MIND, 2);
        r("amethyst", Essence.MIND, 2, Essence.CREATION, 1);
        r("redstone", Essence.BLOOD, 1);
        r("end_stone", Essence.VOID, 2);
        r("purpur", Essence.VOID, 1);
        r("sculk", Essence.VOID, 2);
        r("end_portal", Essence.SPACE, 5);
        r("end_gateway", Essence.SPACE, 5);
        r("tnt", Essence.DESTRUCTION, 3);
        r("quartz", Essence.ORDER, 2);
        r("polished", Essence.ORDER, 1);
        r("crafting_table", Essence.CREATION, 2);
        r("rail", Essence.SPEED, 1);
        r("powered_rail", Essence.SPEED, 2);
        r("blackstone", Essence.SHADOW, 1);
    }

    private EssenceRoller() {}

    public static Essence roll(ServerLevel level, BlockPos origin, RandomSource rnd) {
        double[] s = score(level, origin);
        Essence[] all = Essence.values();
        double[] w = new double[all.length];
        double total = 0.0;
        for (Essence e : all) {
            double sc = Mth.clamp(s[e.ordinal()], -30.0, 40.0);
            w[e.ordinal()] = e.baseWeight * Math.pow(2.0, sc / 10.0);
            total += w[e.ordinal()];
        }
        double pick = rnd.nextDouble() * total;
        for (Essence e : all) {
            pick -= w[e.ordinal()];
            if (pick <= 0) return e;
        }
        return all[all.length - 1];
    }

    private static void add(double[] s, Essence e, double v) {
        s[e.ordinal()] += v;
    }

    private static double[] score(ServerLevel level, BlockPos o) {
        double[] s = new double[Essence.values().length];

        // nearby blocks (positive and negative affinities, with diminishing returns per block type)
        Map<String, Integer> counts = new HashMap<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dy = -RADIUS; dy <= RADIUS; dy++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    m.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    BlockState st = level.getBlockState(m);
                    if (st.isAir()) continue;
                    String path = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                    counts.merge(path, 1, Integer::sum);
                }
            }
        }
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            double factor = Math.sqrt(Math.min(en.getValue(), 16));
            for (Rule rule : RULES) {
                if (!en.getKey().contains(rule.needle)) continue;
                for (int i = 0; i + 1 < rule.pairs.length; i += 2) {
                    add(s, (Essence) rule.pairs[i], ((Integer) rule.pairs[i + 1]) * factor);
                }
            }
        }

        // dimension
        if (level.dimension() == Level.NETHER) {
            add(s, Essence.FIRE, 10);
            add(s, Essence.SOUL, 3);
        } else if (level.dimension() == Level.END) {
            add(s, Essence.VOID, 10);
            add(s, Essence.SPACE, 8);
        }

        // altitude
        if (o.getY() > 140) {
            add(s, Essence.AIR, 8);
            add(s, Essence.LIGHTNING, 2);
        } else if (o.getY() < 0) {
            add(s, Essence.EARTH, 6);
            add(s, Essence.SHADOW, 4);
        }

        // weather and time
        if (level.isThundering()) {
            add(s, Essence.LIGHTNING, 10);
            add(s, Essence.AIR, 3);
        } else if (level.isRaining()) {
            add(s, Essence.WATER, 4);
        }
        if (level.dimension() == Level.OVERWORLD) {
            long t = level.getDayTime() % 24000L;
            if (t > 13000L && t < 23000L) add(s, Essence.SHADOW, 4);
            else add(s, Essence.LIGHT, 2);
        }

        // biome
        String biome = level.getBiome(o).unwrapKey().map(k -> k.location().getPath()).orElse("");
        if (biome.contains("ocean") || biome.contains("river") || biome.contains("beach")) add(s, Essence.WATER, 6);
        if (biome.contains("frozen") || biome.contains("snowy") || biome.contains("ice") || biome.contains("grove")
                || biome.contains("jagged")) add(s, Essence.ICE, 8);
        if (biome.contains("swamp") || biome.contains("mangrove")) add(s, Essence.POISON, 6);
        if (biome.contains("desert") || biome.contains("badlands")) {
            add(s, Essence.FIRE, 3);
            add(s, Essence.EARTH, 2);
        }
        if (biome.contains("jungle") || biome.contains("forest") || biome.contains("flower") || biome.contains("meadow")) {
            add(s, Essence.PLANT, 4);
            add(s, Essence.LIFE, 3);
        }
        if (biome.contains("cave")) add(s, Essence.EARTH, 3);
        if (biome.contains("peaks") || biome.contains("mountain")) add(s, Essence.AIR, 4);
        if (biome.contains("deep_dark")) {
            add(s, Essence.VOID, 4);
            add(s, Essence.SHADOW, 4);
        }
        return s;
    }
}
