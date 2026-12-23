package com.magictech.rune;

import com.magictech.ModRegistry;
import com.magictech.util.Fx;
import com.magictech.util.Tasks;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Trace-Walking style drawing minigame and the Rune Book projection. Nothing is placed in the world: the
 * drawing lives in a session, as a list of points drawn with the Sand Bag.
 *
 * A session is one projected scroll: which diagram, where it is anchored (the accumulator cell), and the points
 * drawn so far, in order.
 *  1. MEMORIZE: the pattern is shown as cyan particle lines for {@link #MEMORIZE_TICKS}.
 *  2. TRACE: the lines vanish. Right-clicking the ground with a Sand Bag adds a point. Each point is joined to the
 *     one before it by a pale particle line. A point on the pattern sparkles cyan; a point off it puffs red.
 *     Right-clicking a point you already placed removes it.
 *  3. The accumulator placed on the magenta cell scores the points (see Diagram.score). A recognised drawing
 *     glows with particle lines around the accumulator.
 * Server side only. Sessions are kept in memory, so a server restart clears them.
 */
public final class DiagramManager {
    /** What happened when a Sand Bag was used. */
    public enum Result { ADDED, REMOVED, OUTSIDE, NO_SESSION }

    /** The guide is shown for this many ticks, then it vanishes and the points must be placed from memory. */
    public static final int MEMORIZE_TICKS = 320;
    /** An unplaced drawing is dropped after this many ticks (10 minutes). */
    private static final long MAX_TICKS = 12000;
    /** Players farther than this from the drawing do not see it, and an unplaced drawing is dropped. */
    private static final double REACH = 64.0;
    /** Spacing of the particles along a line, in blocks. */
    private static final double LINE_STEP = 0.01;

    private static final DustParticleOptions GUIDE = Fx.dust(0x33E6FF, 0.6f);   // memorize guide, cyan
    private static final DustParticleOptions STROKE = Fx.dust(0xD8FBFF, 0.7f);  // the player's own lines, pale
    private static final DustParticleOptions SPARK = Fx.dust(0x33E6FF, 0.8f);   // point on the pattern
    private static final DustParticleOptions GLOW = Fx.dust(0x66FFEE, 0.6f);    // recognised diagram
    private static final DustParticleOptions MAGENTA = Fx.dust(0xFF3DDC, 1.0f); // accumulator cell
    private static final DustParticleOptions RED = Fx.dust(0xFF3030, 1.0f);     // point off the pattern

    public static final class Session {
        public final Diagram diagram;
        final ResourceKey<Level> dim;
        final BlockPos anchor;
        final long startedTick;
        /** The points placed so far, in the order they were placed. Neighbours in this list are joined by lines. */
        public final List<BlockPos> points = new ArrayList<>();

        Session(ResourceKey<Level> dim, BlockPos anchor, Diagram diagram, long startedTick) {
            this.dim = dim;
            this.anchor = anchor;
            this.diagram = diagram;
            this.startedTick = startedTick;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static long tickCounter = 0;

    private DiagramManager() {}

    // ------------------------------------------------------------------ session

    /** A scroll projected on the ground: start the memorize-then-trace drawing with the accumulator cell at {@code anchor}. */
    public static void project(ServerPlayer p, Diagram d, BlockPos anchor) {
        SESSIONS.put(p.getUUID(), new Session(p.level().dimension(), anchor.immutable(), d, tickCounter));
        p.displayClientMessage(Component.literal(d.name + ": memorize the lines. They vanish in "
                + (MEMORIZE_TICKS / 20) + " s, then draw them from memory with a Sand Bag."), true);
        p.level().playSound(null, anchor, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    public static boolean clearFor(UUID player) {
        return SESSIONS.remove(player) != null;
    }

    /** The drawing projected at this accumulator cell, or null if none is being drawn there. */
    @Nullable
    public static Session at(ServerLevel level, BlockPos acc) {
        for (Session s : SESSIONS.values()) {
            if (s.dim.equals(level.dimension()) && s.anchor.equals(acc)) return s;
        }
        return null;
    }

    /** An accumulator recognised a diagram at this spot, so the session is over. */
    public static void completeAt(ServerLevel level, BlockPos anchor) {
        SESSIONS.values().removeIf(s -> s.dim.equals(level.dimension()) && s.anchor.equals(anchor));
    }

    public static void clearAll() {
        SESSIONS.clear();
    }

    /**
     * A Sand Bag was used on the ground at {@code pos}. The point joins the drawing, or is removed if it was already there.
     */
    public static Result addPoint(ServerPlayer p, BlockPos pos) {
        ServerLevel level = (ServerLevel) p.level();
        Session s = SESSIONS.get(p.getUUID());
        if (s == null || !s.dim.equals(level.dimension())) {
            p.displayClientMessage(Component.literal("Project a scroll from your Rune Book first."), true);
            return Result.NO_SESSION;
        }
        BlockPos at = pos.immutable();
        if (!s.diagram.covers(s.anchor, at)) {
            p.displayClientMessage(Component.literal("Stay inside the circle."), true);
            return Result.OUTSIDE;
        }

        if (s.points.remove(at)) {
            level.sendParticles(ParticleTypes.SMOKE, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.01);
            level.playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 0.7f);
            return Result.REMOVED;
        }

        boolean onPattern = s.diagram.isPatternCell(s.anchor, at);
        if (!s.points.isEmpty()) {
            line(level, cell(s.points.get(s.points.size() - 1)), cell(at), STROKE);
        }
        s.points.add(at);
        if (onPattern) {
            level.sendParticles(SPARK, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 12, 0.25, 0.05, 0.25, 0);
            level.playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f, 1.6f);
        } else {
            level.sendParticles(RED, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 8, 0.2, 0.05, 0.2, 0);
            level.playSound(null, at, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.4f, 1.0f);
        }
        return Result.ADDED;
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

            // A placed accumulator keeps its drawing alive until it scores it (completeAt) or is broken.
            boolean placed = level.getBlockState(s.anchor).is(ModRegistry.MANA_ACCUMULATOR.get());
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            boolean near = p != null && p.level() == level && p.distanceToSqr(Vec3.atCenterOf(s.anchor)) <= REACH * REACH;
            if (!placed && (!near || tickCounter - s.startedTick > MAX_TICKS)) {
                it.remove();
                continue;
            }
            if (!near) continue; // kept for the accumulator, but nobody is close enough to see it

            render(level, s, placed);
            if (!placed && tickCounter % 24 == 0) {
                boolean memorizing = tickCounter - s.startedTick < MEMORIZE_TICKS;
                long secondsLeft = (s.startedTick + MEMORIZE_TICKS - tickCounter + 19) / 20;
                p.displayClientMessage(Component.literal(memorizing
                        ? s.diagram.name + ": memorize the lines, " + secondsLeft + " s"
                        : s.diagram.name + ": draw it from memory with a Sand Bag, then place a Mana Accumulator on the magenta cell."), true);
            }
        }
    }

    /** Shows the memorize guide while it lasts, the player's own lines, and the magenta accumulator cell (until placed). */
    private static void render(ServerLevel level, Session s, boolean placed) {
        if (tickCounter - s.startedTick < MEMORIZE_TICKS) {
            drawPattern(level, s.diagram, s.anchor, GUIDE);
        }
        for (int i = 1; i < s.points.size(); i++) {
            line(level, cell(s.points.get(i - 1)), cell(s.points.get(i)), STROKE);
        }
        if (placed) return;
        BlockPos a = s.anchor;
        Fx.ring(level, a.getX() + 0.5, a.getY() + 0.12, a.getZ() + 0.5, 0.4, 8, MAGENTA);
        level.sendParticles(MAGENTA, a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(MAGENTA, a.getX() + 0.5, a.getY() + 0.9, a.getZ() + 0.5, 1, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ particle lines

    /** Draws the pattern as one closed particle line through its cells. */
    public static void drawPattern(ServerLevel level, Diagram d, BlockPos acc, DustParticleOptions dust) {
        int n = d.outline.length;
        for (int i = 0; i < n; i++) {
            int[] a = d.outline[i];
            int[] b = d.outline[(i + 1) % n];
            line(level, cell(acc.offset(a[0], 0, a[1])), cell(acc.offset(b[0], 0, b[1])), dust);
        }
    }

    /** A recognised drawing keeps its lines glowing around the accumulator. */
    public static void glow(ServerLevel level, Diagram d, BlockPos acc) {
        drawPattern(level, d, acc, GLOW);
    }

    /** The middle of a block cell, just above the floor, where the lines are drawn. */
    private static Vec3 cell(BlockPos p) {
        return new Vec3(p.getX() + 0.5, p.getY() + 0.15, p.getZ() + 0.5);
    }

    /** A particle line from one point to another, one particle every {@link #LINE_STEP} blocks. */
    private static void line(ServerLevel level, Vec3 a, Vec3 b, DustParticleOptions dust) {
        int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / LINE_STEP));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            level.sendParticles(dust, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ instant draw (filming shortcut)

    /** Filming shortcut: projects the scroll and draws every pattern point, one after another around the circle. */
    public static void drawInstant(ServerPlayer p, Diagram d, BlockPos acc) {
        project(p, d, acc);
        int i = 0;
        for (int[] c : d.outline) {
            final BlockPos at = acc.offset(c[0], 0, c[1]);
            Tasks.later(i++, () -> {
                addPoint(p, at);
            });
        }
    }
}
