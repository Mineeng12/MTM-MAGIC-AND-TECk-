package com.magictech.rune.logic;

/**
 * The rune spots of one temple. Spot 0 is always the single centre spot. Spots 1 and up sit on a ring at equal
 * angles, counted counter-clockwise from due east. Columns run west to east and rows run north to south, both from 0.
 *
 * Pure Java on purpose: nothing here touches Minecraft, so the rune logic can be checked outside the game.
 */
public final class Temple {

    public enum Size {
        /** 3x3 temple: the centre plus 4 on the ring, 5 spots in all. The ring is exact: one block out, every 90 degrees. */
        SMALL(3, 4, 1, 1, 1.0, 1.0, 1.0, 0.0),
        /**
         * 10x10 temple: the centre plus 14 on the ring, 15 spots in all. An even square has no middle block, so the
         * centre is block (4,4) and the ring is centred on (4.5, 4.5). The radius and starting angle were chosen by a
         * search so that, after rounding to whole blocks, neighbouring spots are between 1.41 and 2.00 blocks apart.
         */
        LARGE(10, 14, 4, 4, 4.5, 4.5, 3.5, 0.10);

        public final int width;
        public final int ringSpots;
        final int centreCol;
        final int centreRow;
        final double ringCol;
        final double ringRow;
        final double radius;
        final double phase;

        Size(int width, int ringSpots, int centreCol, int centreRow, double ringCol, double ringRow, double radius,
             double phase) {
            this.width = width;
            this.ringSpots = ringSpots;
            this.centreCol = centreCol;
            this.centreRow = centreRow;
            this.ringCol = ringCol;
            this.ringRow = ringRow;
            this.radius = radius;
            this.phase = phase;
        }

        public int spotCount() {
            return 1 + ringSpots;
        }
    }

    private final Size size;
    private final int[][] spots; // spots[i] = {column, row}

    private Temple(Size size) {
        this.size = size;
        this.spots = new int[size.spotCount()][];
        this.spots[0] = new int[]{size.centreCol, size.centreRow};
        for (int i = 0; i < size.ringSpots; i++) {
            double angle = size.phase + 2 * Math.PI * i / size.ringSpots;
            int col = (int) Math.round(size.ringCol + size.radius * Math.cos(angle));
            int row = (int) Math.round(size.ringRow + size.radius * Math.sin(angle));
            this.spots[i + 1] = new int[]{col, row};
        }
    }

    public static Temple of(Size size) {
        return new Temple(size);
    }

    public Size size() {
        return size;
    }

    public int spotCount() {
        return spots.length;
    }

    public int column(int spot) {
        return spots[spot][0];
    }

    public int row(int spot) {
        return spots[spot][1];
    }

    public boolean isCentre(int spot) {
        return spot == 0;
    }
}
