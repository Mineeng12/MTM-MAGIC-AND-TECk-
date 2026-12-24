package com.magictech.rune;

import com.magictech.ModRegistry;
import com.magictech.block.ManaAccumulatorBlockEntity;
import com.magictech.rune.logic.RuneDef;
import com.magictech.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Drawing the runes of a temple, and the Rune Book projection. Nothing is placed in the world while drawing: the runes
 * live in a session (one per player) until a Mana Accumulator binds to them.
 *
 * A session is one projected scroll: which diagram, where its temple's centre is (the anchor), and the runes placed so far.
 *  1. MEMORIZE: for {@link #MEMORIZE_TICKS} the target runes are shown in their colours on their spots.
 *  2. PLACE: the runes vanish. Right-click a rune spot with a Sand Bag while holding a rune in your other hand to place it.
 *     A right spot sparkles; a wrong one puffs red. Right-click a placed spot with an empty other hand to take the rune off.
 *  3. A Mana Accumulator placed on an accumulator spot scores the runes (see Diagram.score) and binds to them.
 * Server side only. Sessions are kept in memory, so a server restart clears them.
 */
public final class DiagramManager {
    /** What a Sand Bag use did. */
    public enum Result { PLACED, REPLACED, REMOVED, RESERVED, OUTSIDE, NO_SESSION, NOTHING }

    /** The target runes are shown for this many ticks, then they vanish and must be placed from memory. */
    public static final int MEMORIZE_TICKS = 120;
    /** An unplaced drawing is dropped after this many ticks (10 minutes). */
    private static final long MAX_TICKS = 12000;
    /** A drawing with an accumulator on it is dropped after this many ticks (30 minutes). */
    private static final long LONG_TICKS = 36000;
    /** Players farther than this from the drawing do not see it. */
    private static final double REACH = 64.0;

    private static final DustParticleOptions PALE = Fx.dust(0xD8FBFF, 0.5f);
    private static final DustParticleOptions MAGENTA = Fx.dust(0xFF3DDC, 1.0f);
    private static final DustParticleOptions RED = Fx.dust(0xFF3030, 1.0f);
    private static final DustParticleOptions SPARK = Fx.dust(0x33E6FF, 0.8f);

    public static final class Session {
        public final Diagram diagram;
        /** The temple's centre block. */
        public final BlockPos anchor;
        final ResourceKey<Level> dim;
        final long startedTick;
        /** The runes placed so far, by spot. */
        public final Map<Integer, String> placed = new TreeMap<>();

        Session(ResourceKey<Level> dim, BlockPos anchor, Diagram diagram, long startedTick) {
            this.dim = dim;
            this.anchor = anchor;
            this.diagram = diagram;
            this.startedTick = startedTick;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static long tickCounter = 0;

    private DiagramManager() {
    }

    // ------------------------------------------------------------------ session

    /** A scroll projected on the ground: starts the memorize-then-place drawing with the temple centre at {@code anchor}. */
    public static void project(ServerPlayer p, Diagram d, BlockPos anchor) {
        SESSIONS.put(p.getUUID(), new Session(p.level().dimension(), anchor.immutable(), d, tickCounter));
        p.displayClientMessage(Component.literal(d.name + ": memorize the runes. They vanish in "
                + (MEMORIZE_TICKS / 20) + " s, then place them from memory with a Sand Bag (rune in your other hand)."), true);
        p.level().playSound(null, anchor, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    public static boolean clearFor(UUID player) {
        return SESSIONS.remove(player) != null;
    }

    public static void clearAll() {
        SESSIONS.clear();
    }

    /** The drawing that has an accumulator spot on this block, or null if there is none. */
    @Nullable
    public static Session drawingAt(ServerLevel level, BlockPos pos) {
        for (Session s : SESSIONS.values()) {
            if (!s.dim.equals(level.dimension())) continue;
            int spot = Layout.spotAt(s.diagram, s.anchor, pos);
            if (spot >= 0 && s.diagram.isAccumulator(spot)) return s;
        }
        return null;
    }

    /**
     * A Sand Bag was used on the ground at {@code pos}. {@code rune} is the rune held in the other hand, or null.
     * With a rune: it is placed on the spot (replacing any rune there). Without one: a placed rune is taken off.
     */
    public static Result use(ServerPlayer p, BlockPos pos, @Nullable String rune) {
        ServerLevel level = (ServerLevel) p.level();
        Session s = SESSIONS.get(p.getUUID());
        if (s == null || !s.dim.equals(level.dimension())) {
            p.displayClientMessage(Component.literal("Project a scroll from your Rune Book first."), true);
            return Result.NO_SESSION;
        }
        int spot = Layout.spotAt(s.diagram, s.anchor, pos);
        if (spot < 0) {
            p.displayClientMessage(Component.literal("That is not a rune spot of this temple."), true);
            return Result.OUTSIDE;
        }
        if (s.diagram.isAccumulator(spot)) {
            p.displayClientMessage(Component.literal("That spot is for a Mana Accumulator."), true);
            return Result.RESERVED;
        }

        String before = s.placed.get(spot);
        Vec3 c = cell(pos);
        if (rune == null) {
            if (before == null) {
                p.displayClientMessage(Component.literal("Hold a rune in your other hand to place it on this spot."), true);
                return Result.NOTHING;
            }
            s.placed.remove(spot);
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 0.2, c.z, 6, 0.15, 0.05, 0.15, 0.01);
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 0.7f);
            return Result.REMOVED;
        }
        if (rune.equals(before)) {
            p.displayClientMessage(Component.literal("That rune is already on this spot."), true);
            return Result.NOTHING;
        }

        s.placed.put(spot, rune);
        if (rune.equals(s.diagram.runes.get(spot))) {
            level.sendParticles(SPARK, c.x, c.y + 0.2, c.z, 12, 0.25, 0.05, 0.25, 0);
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f, 1.6f);
        } else {
            level.sendParticles(RED, c.x, c.y + 0.2, c.z, 8, 0.2, 0.05, 0.2, 0);
            level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.4f, 1.0f);
        }
        RuneDef def = Runes.REGISTRY.rune(rune);
        String what = def == null ? rune : def.name();
        p.displayClientMessage(Component.literal(what + " placed. " + s.placed.size() + " of "
                + s.diagram.runes.size() + " runes on the temple."), true);
        return before == null ? Result.PLACED : Result.REPLACED;
    }

    /** The score of the player's current drawing for the action bar, or null when nothing is projected. */
    @Nullable
    public static Component scoreText(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        if (s == null) return null;
        return Component.literal(s.diagram.name + ": " + s.diagram.score(s.placed) + "% (needs "
                + Diagram.PASS_PERCENT + "%)");
    }

    // ------------------------------------------------------------------ ticking

    public static void tick(MinecraftServer server) {
        tickCounter++;
        if (SESSIONS.isEmpty() || tickCounter % 8 != 0) return;

        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> en = it.next();
            Session s = en.getValue();
            ServerLevel level = server.getLevel(s.dim);
            if (level == null) {
                it.remove();
                continue;
            }

            int accumulatorsPlaced = 0;
            int accumulatorsBound = 0;
            for (int a : s.diagram.accumulators) {
                BlockPos at = Layout.blockOf(s.diagram, s.anchor, a);
                if (level.getBlockState(at).is(ModRegistry.MANA_ACCUMULATOR.get())) accumulatorsPlaced++;
                if (level.getBlockEntity(at) instanceof ManaAccumulatorBlockEntity be && be.isBound(s.diagram.id, a)) {
                    accumulatorsBound++;
                }
            }
            // Every accumulator is bound: the accumulators carry the drawing from here.
            if (accumulatorsBound == s.diagram.accumulators.size()) {
                it.remove();
                continue;
            }

            long age = tickCounter - s.startedTick;
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            boolean near = p != null && p.level() == level
                    && p.distanceToSqr(Vec3.atCenterOf(s.anchor)) <= REACH * REACH;
            if (age > LONG_TICKS || (accumulatorsPlaced == 0 && (!near || age > MAX_TICKS))) {
                it.remove();
                continue;
            }
            if (!near) continue;

            render(level, s, accumulatorsPlaced);
            if (tickCounter % 24 == 0) {
                if (age < MEMORIZE_TICKS) {
                    long left = Math.max(0, (MEMORIZE_TICKS - age + 19) / 20);
                    p.displayClientMessage(Component.literal(s.diagram.name + ": memorize the runes, " + left + " s"), true);
                } else {
                    p.displayClientMessage(Component.literal(s.diagram.name + ": place the runes from memory with a Sand Bag, then place a Mana Accumulator on each magenta spot."), true);
                }
            }
        }
    }

    /** Shows the target runes while memorizing, the runes placed so far, and the empty accumulator spots. */
    private static void render(ServerLevel level, Session s, int accumulatorsPlaced) {
        Diagram d = s.diagram;
        boolean memorizing = tickCounter - s.startedTick < MEMORIZE_TICKS;
        for (int spot = 0; spot < d.temple.spotCount(); spot++) {
            BlockPos block = Layout.blockOf(d, s.anchor, spot);
            Vec3 c = cell(block);
            if (d.isAccumulator(spot)) {
                if (!level.getBlockState(block).is(ModRegistry.MANA_ACCUMULATOR.get())) {
                    Fx.ring(level, c.x, c.y, c.z, 0.4, 8, MAGENTA);
                }
                continue;
            }
            String shown = s.placed.get(spot);
            if (shown == null && memorizing) shown = d.runes.get(spot);
            if (shown != null) {
                showRune(level, c, shown);
            } else {
                level.sendParticles(PALE, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            }
        }
    }

    /** A recognised temple shows its runes in their colours, on their spots. */
    public static void showRunes(ServerLevel level, Diagram d, BlockPos anchor, Map<Integer, String> runes) {
        for (Map.Entry<Integer, String> e : runes.entrySet()) {
            showRune(level, cell(Layout.blockOf(d, anchor, e.getKey())), e.getValue());
        }
    }

    private static void showRune(ServerLevel level, Vec3 c, String runeId) {
        level.sendParticles(Fx.dust(colourOf(runeId), 1.0f), c.x, c.y + 0.5, c.z, 4, 0.18, 0.25, 0.18, 0);
    }

    /** The colour each rune shows in (the same colours as the rune textures). */
    public static int colourOf(String runeId) {
        return switch (runeId) {
            case "explosion" -> 0xE8842A;
            case "invisibility" -> 0xC9D3E3;
            case "jump" -> 0x7CFF6B;
            case "speed" -> 0xFFE14D;
            case "mind" -> 0xC77DFF;
            case "light" -> 0xFFF6C2;
            case "life" -> 0xFF5C8A;
            case "plant" -> 0x3FAE5A;
            case "chaos" -> 0x8A4DFF;
            case "lightning" -> 0x7FE3FF;
            default -> 0xFFFFFF;
        };
    }

    /** The middle of a block, just above the floor, where a rune is drawn. */
    private static Vec3 cell(BlockPos p) {
        return new Vec3(p.getX() + 0.5, p.getY() + 0.15, p.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ filming shortcut

    /** Filming shortcut: projects the scroll and fills in every target rune at once. */
    public static void drawInstant(ServerPlayer p, Diagram d, BlockPos anchor) {
        project(p, d, anchor);
        Session s = SESSIONS.get(p.getUUID());
        if (s != null) s.placed.putAll(d.runes);
        p.displayClientMessage(Component.literal(d.name + ": runes drawn (filming shortcut). Place the accumulators on the magenta spots."), true);
    }
}
