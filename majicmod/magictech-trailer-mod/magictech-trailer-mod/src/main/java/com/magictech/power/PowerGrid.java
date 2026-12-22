package com.magictech.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Moves energy from a supplier (a generator or an energy cube) to the power blocks that can take it.
 *
 * The network is found by walking connected wires from the supplier. Power blocks touching the walk are the
 * end points: they are never walked through. The slowest wire on the walk caps how much moves per tick.
 * Suppliers call distribute() every PASS_TICKS ticks.
 */
public final class PowerGrid {
    private PowerGrid() {}

    public static final int PASS_TICKS = 2;
    /** Walks stop after this many wires, so a huge cable mesh cannot stall the server. */
    private static final int MAX_WIRES = 256;
    /** Energy per tick when a supplier touches a machine with no wire in between. */
    private static final int DIRECT_RATE = 64;

    public static void distribute(Level level, BlockPos origin, PowerBlockEntity source) {
        if (!source.canSupply() || source.energy() <= 0) return;

        Set<BlockPos> wires = new HashSet<>();
        Set<BlockPos> ends = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        int slowest = Integer.MAX_VALUE;

        for (Direction d : Direction.values()) {
            BlockPos n = origin.relative(d);
            if (isWire(level, n)) {
                if (wires.add(n)) queue.add(n);
            } else if (level.getBlockEntity(n) instanceof PowerBlockEntity) {
                ends.add(n);
            }
        }

        while (!queue.isEmpty() && wires.size() <= MAX_WIRES) {
            BlockPos w = queue.poll();
            BlockState ws = level.getBlockState(w);
            slowest = Math.min(slowest, ((WireBlock) ws.getBlock()).tier.rate);
            for (Direction d : Direction.values()) {
                if (!ws.getValue(WireBlock.PROPS.get(d))) continue;
                BlockPos n = w.relative(d);
                if (isWire(level, n)) {
                    if (wires.add(n)) queue.add(n);
                } else if (level.getBlockEntity(n) instanceof PowerBlockEntity) {
                    ends.add(n);
                }
            }
        }

        List<PowerBlockEntity> suppliers = new ArrayList<>();
        List<PowerBlockEntity> sinks = new ArrayList<>();
        suppliers.add(source);
        for (BlockPos e : ends) {
            if (e.equals(origin)) continue;
            if (!(level.getBlockEntity(e) instanceof PowerBlockEntity pb)) continue;
            if (pb.canSupply() && pb.energy() > 0) suppliers.add(pb);
            if (pb.canAccept() && pb.energy() < pb.capacity()) sinks.add(pb);
        }
        if (sinks.isEmpty()) return;

        int perTick = slowest == Integer.MAX_VALUE ? DIRECT_RATE : slowest;
        int budget = perTick * PASS_TICKS;

        for (PowerBlockEntity sink : sinks) {
            for (PowerBlockEntity s : suppliers) {
                if (budget <= 0) return;
                if (s == sink) continue;
                int take = Math.min(Math.min(sink.capacity() - sink.energy(), s.energy()), budget);
                if (take <= 0) continue;
                int removed = s.extract(take);
                int accepted = sink.insert(removed);
                if (accepted < removed) s.insert(removed - accepted);
                budget -= accepted;
            }
        }
    }

    private static boolean isWire(BlockGetter level, BlockPos p) {
        return level.getBlockState(p).getBlock() instanceof WireBlock;
    }
}
