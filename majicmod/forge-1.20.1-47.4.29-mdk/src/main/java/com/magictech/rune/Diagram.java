package com.magictech.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The five diagrams, one per scroll. Sizes follow the design doc (small 3x3, medium 6x6, large 10x10).
 * The doc leaves the catalog open, so the two extra diagrams (Launch, Healing) and all effects are TRAILER PLACEHOLDERS.
 *
 * Layout letters:  S = a pattern point,  A = the cell where the Mana Accumulator goes,  . = empty.
 * Rows run north to south, columns west to east. Build on FLAT ground.
 *
 * Drawing is a Trace-Walking style minigame: the pattern is shown as particle lines for a few seconds, then it
 * vanishes and the player places points from memory with a Sand Bag. Nothing is placed in the world. The points
 * live in a {@link DiagramManager} session. {@link #score} grades them and {@link #PASS_PERCENT} is the bar.
 */
public final class Diagram {
    public enum Kind { TRAP, LAUNCH, DISGUISE, HEALING, ANOMALY }

    /** Score needed to recognise a diagram (Trace-Walking's first Power Moon needs 80 points too). */
    public static final int PASS_PERCENT = 60;

    public static final Diagram TRAP = new Diagram("trap", "Trap Diagram (small 3x3)", Kind.TRAP, 200, new String[]{
            "SSS",
            "SAS",
            "SSS"});

    public static final Diagram LAUNCH = new Diagram("launch", "Launch Circle (small 3x3)", Kind.LAUNCH, 150, new String[]{
            ".S.",
            "SAS",
            ".S."});

    public static final Diagram DISGUISE = new Diagram("disguise", "Disguise Circle (medium 6x6)", Kind.DISGUISE, 300, new String[]{
            ".SSSS.",
            "SS..SS",
            "S.AS.S",
            "S.SS.S",
            "SS..SS",
            ".SSSS."});

    public static final Diagram HEALING = new Diagram("healing", "Healing Ring (medium 6x6)", Kind.HEALING, 250, new String[]{
            ".SSSS.",
            "S....S",
            "S.A..S",
            "S....S",
            "S....S",
            ".SSSS."});

    public static final Diagram ANOMALY = new Diagram("anomaly", "Anomaly Circle (large 10x10)", Kind.ANOMALY, 800, new String[]{
            "...SSSS...",
            ".SS....SS.",
            ".S..SS..S.",
            "S..S..S..S",
            "S.S.AS.S.S",
            "S.S.SS.S.S",
            "S..S..S..S",
            ".S..SS..S.",
            ".SS....SS.",
            "...SSSS..."});

    /** Smallest first. The order is also the order of the scrolls in the Rune Book. */
    public static final List<Diagram> ALL = List.of(TRAP, LAUNCH, DISGUISE, HEALING, ANOMALY);

    public final String id;
    public final String name;
    public final Kind kind;
    public final int manaCost;
    public final int size;
    /** Pattern cells as {dx, dz} offsets from the accumulator cell. */
    public final int[][] cells;
    /** The same cells in loop order around the accumulator, so the pattern can be drawn as one closed particle line. */
    public final int[][] outline;
    private final String[] rows;
    private final int ac; // column of A
    private final int ar; // row of A

    private Diagram(String id, String name, Kind kind, int manaCost, String[] rows) {
        this.id = id;
        this.name = name;
        this.kind = kind;
        this.manaCost = manaCost;
        this.rows = rows;
        this.size = rows.length;
        int aCol = 0;
        int aRow = 0;
        for (int r = 0; r < rows.length; r++) {
            int c = rows[r].indexOf('A');
            if (c >= 0) {
                aCol = c;
                aRow = r;
            }
        }
        this.ac = aCol;
        this.ar = aRow;
        List<int[]> list = new ArrayList<>();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == 'S') list.add(new int[]{c - aCol, r - aRow});
            }
        }
        this.cells = list.toArray(new int[0][]);

        List<int[]> loop = new ArrayList<>(list);
        loop.sort(Comparator.comparingDouble((int[] c) -> Math.atan2(c[1], c[0]))
                .thenComparingInt(c -> c[0] * c[0] + c[1] * c[1]));
        this.outline = loop.toArray(new int[0][]);
    }

    @Nullable
    public static Diagram byId(String id) {
        for (Diagram d : ALL) {
            if (d.id.equals(id)) return d;
        }
        return null;
    }

    private int col(BlockPos acc, BlockPos p) {
        return p.getX() - acc.getX() + ac;
    }

    private int row(BlockPos acc, BlockPos p) {
        return p.getZ() - acc.getZ() + ar;
    }

    /** Whether a point lies inside the diagram's square, on the accumulator's floor. */
    public boolean covers(BlockPos acc, BlockPos p) {
        int c = col(acc, p);
        int r = row(acc, p);
        return p.getY() == acc.getY() && c >= 0 && c < size && r >= 0 && r < size;
    }

    /** Whether a point is one of the pattern cells. */
    public boolean isPatternCell(BlockPos acc, BlockPos p) {
        return covers(acc, p) && rows[row(acc, p)].charAt(col(acc, p)) == 'S';
    }

    /**
     * The score for the placed points, 0 to 100. Each point on a pattern cell adds one; each point off the
     * pattern (inside the square) takes one away. The total is divided by the number of pattern cells.
     */
    public int score(Collection<BlockPos> placed, BlockPos acc) {
        int correct = 0;
        int extra = 0;
        for (BlockPos p : placed) {
            if (isPatternCell(acc, p)) correct++;
            else extra++;
        }
        return Math.max(0, correct - extra) * 100 / cells.length;
    }

    /** The whole square the diagram covers, a bit taller than a player. */
    public AABB footprint(BlockPos acc) {
        double x0 = acc.getX() - ac;
        double z0 = acc.getZ() - ar;
        return new AABB(x0, acc.getY() - 0.2, z0, x0 + size, acc.getY() + 2.5, z0 + size);
    }

    /** Middle of the footprint, at floor level. */
    public Vec3 center(BlockPos acc) {
        return new Vec3(acc.getX() - ac + size / 2.0, acc.getY(), acc.getZ() - ar + size / 2.0);
    }
}
