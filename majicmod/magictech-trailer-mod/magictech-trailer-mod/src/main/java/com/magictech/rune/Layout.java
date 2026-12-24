package com.magictech.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Maps a scroll's temple onto the world. The temple's centre block is the anchor; every other spot is an offset from
 * it on the same floor. Server and client both use these, so a rune on a spot is always the same block.
 */
public final class Layout {
    private Layout() {
    }

    /** The world block of a spot. */
    public static BlockPos blockOf(Diagram d, BlockPos anchor, int spot) {
        return anchor.offset(d.temple.column(spot) - d.temple.centreColumn(), 0,
                d.temple.row(spot) - d.temple.centreRow());
    }

    /** The spot on a block, or -1 if the block is not a spot of this temple. */
    public static int spotAt(Diagram d, BlockPos anchor, BlockPos p) {
        if (p.getY() != anchor.getY()) return -1;
        int col = p.getX() - anchor.getX() + d.temple.centreColumn();
        int row = p.getZ() - anchor.getZ() + d.temple.centreRow();
        return d.temple.spotAt(col, row);
    }

    /** The anchor (the temple's centre block) that a block holding a given spot belongs to. */
    public static BlockPos anchorOf(Diagram d, BlockPos block, int spot) {
        return block.offset(-(d.temple.column(spot) - d.temple.centreColumn()), 0,
                -(d.temple.row(spot) - d.temple.centreRow()));
    }

    /** The whole square of the temple, a bit taller than a player. */
    public static AABB footprint(Diagram d, BlockPos anchor) {
        double x0 = anchor.getX() - d.temple.centreColumn();
        double z0 = anchor.getZ() - d.temple.centreRow();
        double w = d.size.width;
        return new AABB(x0, anchor.getY() - 0.2, z0, x0 + w, anchor.getY() + 2.5, z0 + w);
    }

    /** The middle of the square, at floor level. */
    public static Vec3 centre(Diagram d, BlockPos anchor) {
        double x0 = anchor.getX() - d.temple.centreColumn();
        double z0 = anchor.getZ() - d.temple.centreRow();
        double half = d.size.width / 2.0;
        return new Vec3(x0 + half, anchor.getY(), z0 + half);
    }
}
