package com.magictech.rune.logic;

import com.magictech.rune.logic.Temple.Size;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks the rune logic against the rules in the design. The sandbox runner and the in-game check command both call
 * {@link #run()}, so they always run the same checks. Each line starts with PASS or FAIL.
 */
public final class RuneSelfCheck {
    private final Interpreter interp = new Interpreter(RuneRegistry.standard());
    private final List<String> lines = new ArrayList<>();
    private int total;
    private int failed;

    private RuneSelfCheck() {
    }

    public static List<String> run() {
        RuneSelfCheck c = new RuneSelfCheck();
        c.checkLayouts();
        c.checkRules();
        c.checkRegistry();
        c.lines.add(c.total + " checks, " + c.failed + " failed");
        return c.lines;
    }

    private void check(String name, boolean ok, String detail) {
        total++;
        if (ok) {
            lines.add("PASS " + name);
        } else {
            failed++;
            lines.add("FAIL " + name + " - " + detail);
        }
    }

    private Result go(Size size, Placement... ps) {
        return interp.interpret(Temple.of(size), List.of(ps));
    }

    private static boolean behavioursAre(Result r, Behaviour... expected) {
        return r.behaviours().equals(List.of(expected));
    }

    private void checkLayouts() {
        for (Size size : Size.values()) {
            Temple t = Temple.of(size);
            String label = size.width + "x" + size.width;
            check(label + " temple holds " + size.spotCount() + " spots", t.spotCount() == size.spotCount(),
                    "has " + t.spotCount());
            check(label + " centre spot is block " + size.centreCol + "," + size.centreRow,
                    t.column(0) == size.centreCol && t.row(0) == size.centreRow,
                    "centre at " + t.column(0) + "," + t.row(0));
            check(label + " spots are distinct and inside the square", distinctInside(t), "overlap or outside");

            boolean findable = true;
            for (int s = 0; s < t.spotCount(); s++) {
                if (t.spotAt(t.column(s), t.row(s)) != s) findable = false;
            }
            check(label + " every spot can be found from its own block", findable, "a spot is not found from its block");
            check(label + " a corner block is not a spot", t.spotAt(0, 0) == -1, "corner is spot " + t.spotAt(0, 0));

            double dev = ringDeviation(t);
            check(label + " ring spots sit on one circle", dev <= 0.75, "off the circle by " + dev);
            double gap = ringGapSpread(t);
            check(label + " neighbouring ring spots are evenly spaced (within 1 block)", gap <= 1.0,
                    "gaps differ by " + gap);
            double neighbour = nearestNeighbour(t);
            check(label + " spots do not overlap", neighbour >= 1.0, "closest pair is " + neighbour);
            if (size != Size.SMALL) {
                // A 3x3 ring is one block out by design, so only the larger temples must keep the ring clear of the centre.
                double near = nearestToCentre(t);
                check(label + " ring spots stay clear of the centre", near >= 2.0, "nearest is " + near);
            }
        }
    }

    private void checkRules() {
        Result trapCentre = go(Size.SMALL, new Placement(1, "explosion"), new Placement(0, "invisibility"));
        check("explosion + invisibility on the centre makes a trap over the whole temple",
                trapCentre.status() == Result.Status.COMPOSED && behavioursAre(trapCentre, Behaviour.TRAP)
                        && trapCentre.composedScope() == Effect.Scope.WHOLE && trapCentre.effects().isEmpty(),
                trapCentre.summary());

        Result trapRing = go(Size.SMALL, new Placement(1, "explosion"), new Placement(2, "invisibility"));
        check("the same runes off the centre make a local trap, so position matters",
                behavioursAre(trapRing, Behaviour.TRAP) && trapRing.composedScope() == Effect.Scope.LOCAL
                        && trapRing.composedAnchor() == 1,
                trapRing.summary());

        Result reversed = go(Size.SMALL, new Placement(0, "invisibility"), new Placement(1, "explosion"));
        check("input order does not change the result", reversed.summary().equals(trapCentre.summary()),
                "differs:\n" + reversed.summary());

        Result again = go(Size.SMALL, new Placement(1, "explosion"), new Placement(0, "invisibility"));
        check("identical input gives identical output", again.summary().equals(trapCentre.summary()),
                "differs on a second run");

        Result unsupported = go(Size.SMALL, new Placement(0, "invisibility"), new Placement(1, "speed"));
        check("invisibility + speed has no rule, so each keeps its own effect over the whole temple",
                unsupported.status() == Result.Status.FALLBACK && unsupported.effects().size() == 2
                        && unsupported.effects().get(0).ownEffect().equals("conceal")
                        && unsupported.effects().get(0).scope() == Effect.Scope.WHOLE
                        && unsupported.effects().get(1).ownEffect().equals("speed")
                        && unsupported.effects().get(1).scope() == Effect.Scope.WHOLE,
                unsupported.summary());

        Result mixed = go(Size.SMALL, new Placement(1, "explosion"), new Placement(0, "invisibility"),
                new Placement(2, "speed"));
        check("a trap plus an unused speed rune keeps speed as its own leftover effect over the whole temple",
                mixed.status() == Result.Status.COMPOSED && behavioursAre(mixed, Behaviour.TRAP)
                        && mixed.effects().size() == 1 && mixed.effects().get(0).runeId().equals("speed")
                        && mixed.effects().get(0).spot() == 2 && mixed.effects().get(0).scope() == Effect.Scope.WHOLE,
                mixed.summary());

        Result launch = go(Size.SMALL, new Placement(1, "jump"), new Placement(2, "speed"));
        check("jump + speed makes a launch", launch.status() == Result.Status.COMPOSED
                && behavioursAre(launch, Behaviour.LAUNCH), launch.summary());

        Result disguise = go(Size.SMALL, new Placement(1, "mind"), new Placement(2, "light"));
        check("mind + light makes a disguise", disguise.status() == Result.Status.COMPOSED
                && behavioursAre(disguise, Behaviour.DISGUISE), disguise.summary());

        Result heal = go(Size.SMALL, new Placement(1, "life"), new Placement(2, "plant"));
        check("life + plant makes a healing ring", heal.status() == Result.Status.COMPOSED
                && behavioursAre(heal, Behaviour.HEALING), heal.summary());

        Result anomaly = go(Size.SMALL, new Placement(1, "chaos"), new Placement(2, "lightning"));
        check("chaos + lightning makes an anomaly", anomaly.status() == Result.Status.COMPOSED
                && behavioursAre(anomaly, Behaviour.ANOMALY), anomaly.summary());

        Result noEffect = go(Size.SMALL, new Placement(1, "mind"), new Placement(2, "life"));
        check("runes with no rule and no standalone effect are reported as such",
                noEffect.status() == Result.Status.FALLBACK && noEffect.effects().size() == 2
                        && noEffect.effects().get(0).ownEffect() == null
                        && noEffect.effects().get(1).ownEffect() == null,
                noEffect.summary());

        Result unsupportedFire = go(Size.SMALL, new Placement(1, "explosion"), new Placement(2, "speed"));
        check("explosion + speed has no rule, so it falls back safely",
                unsupportedFire.status() == Result.Status.FALLBACK, unsupportedFire.summary());

        Result single = go(Size.SMALL, new Placement(1, "explosion"));
        check("a diagram with one rune is refused", single.status() == Result.Status.INVALID
                && single.reason().contains("at least 2"), single.summary());

        Result tooFar = go(Size.SMALL, new Placement(5, "explosion"), new Placement(0, "invisibility"));
        check("a 3x3 temple refuses spot 5", tooFar.status() == Result.Status.INVALID, tooFar.summary());

        Result mediumEdge = go(Size.MEDIUM, new Placement(8, "explosion"), new Placement(0, "invisibility"));
        check("a 7x7 temple accepts spot 8 and makes a trap",
                mediumEdge.status() == Result.Status.COMPOSED && behavioursAre(mediumEdge, Behaviour.TRAP),
                mediumEdge.summary());

        Result mediumOver = go(Size.MEDIUM, new Placement(9, "explosion"), new Placement(0, "invisibility"));
        check("a 7x7 temple refuses spot 9", mediumOver.status() == Result.Status.INVALID, mediumOver.summary());

        Result largeEdge = go(Size.LARGE, new Placement(14, "explosion"), new Placement(0, "invisibility"));
        check("a 10x10 temple accepts spot 14",
                largeEdge.status() == Result.Status.COMPOSED && behavioursAre(largeEdge, Behaviour.TRAP),
                largeEdge.summary());

        Result largeOver = go(Size.LARGE, new Placement(15, "explosion"), new Placement(0, "invisibility"));
        check("a 10x10 temple refuses spot 15", largeOver.status() == Result.Status.INVALID, largeOver.summary());

        Result twice = go(Size.SMALL, new Placement(1, "explosion"), new Placement(1, "invisibility"));
        check("two runes on one spot are refused", twice.status() == Result.Status.INVALID, twice.summary());

        Result unknown = go(Size.SMALL, new Placement(1, "explosion"), new Placement(2, "nonsense"));
        check("an unknown rune is refused", unknown.status() == Result.Status.INVALID
                && unknown.reason().contains("unknown"), unknown.summary());

        Result alone = interp.interpretSingle("explosion");
        check("explosion used on its own explodes", alone.status() == Result.Status.INDEPENDENT
                && alone.effects().get(0).ownEffect().equals("explode"), alone.summary());
    }

    private void checkRegistry() {
        check("ten standard runes are registered", RuneRegistry.standard().runes().size() == 10,
                "has " + RuneRegistry.standard().runes().size());

        RuneRegistry extended = RuneRegistry.standard();
        extended.add(new RuneDef("shield", "Shield", Set.of("shield"), "block"),
                new Rule("shield_launch", Set.of("shield", "speed"), "launch"));
        Result shield = new Interpreter(extended).interpret(Temple.of(Size.SMALL),
                List.of(new Placement(1, "shield"), new Placement(2, "speed")));
        check("a new rune added only through its definition composes without changing the interpreter",
                shield.status() == Result.Status.COMPOSED && behavioursAre(shield, Behaviour.LAUNCH),
                shield.summary());
    }

    private static boolean distinctInside(Temple t) {
        int width = t.size().width;
        Set<String> seen = new HashSet<>();
        for (int s = 0; s < t.spotCount(); s++) {
            int c = t.column(s);
            int r = t.row(s);
            if (c < 0 || r < 0 || c >= width || r >= width) return false;
            if (!seen.add(c + "," + r)) return false;
        }
        return true;
    }

    /** How far the ring spots stray from the circle of the size's radius, around the ring centre. */
    private static double ringDeviation(Temple t) {
        Size s = t.size();
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (int i = 1; i < t.spotCount(); i++) {
            double d = Math.hypot(t.column(i) - s.ringCol, t.row(i) - s.ringRow);
            lo = Math.min(lo, d);
            hi = Math.max(hi, d);
        }
        return Math.max(s.radius - lo, hi - s.radius);
    }

    /** Going round the ring, the largest gap between neighbouring spots minus the smallest. */
    private static double ringGapSpread(Temple t) {
        Size s = t.size();
        List<int[]> ring = new ArrayList<>();
        for (int i = 1; i < t.spotCount(); i++) {
            ring.add(new int[]{t.column(i), t.row(i)});
        }
        ring.sort(Comparator.comparingDouble((int[] p) -> Math.atan2(p[1] - s.ringRow, p[0] - s.ringCol)));
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (int i = 0; i < ring.size(); i++) {
            int[] a = ring.get(i);
            int[] b = ring.get((i + 1) % ring.size());
            double gap = Math.hypot(a[0] - b[0], a[1] - b[1]);
            lo = Math.min(lo, gap);
            hi = Math.max(hi, gap);
        }
        return hi - lo;
    }

    private static double nearestToCentre(Temple t) {
        double best = Double.MAX_VALUE;
        for (int s = 1; s < t.spotCount(); s++) {
            best = Math.min(best, Math.hypot(t.column(s) - t.column(0), t.row(s) - t.row(0)));
        }
        return best;
    }

    private static double nearestNeighbour(Temple t) {
        double best = Double.MAX_VALUE;
        for (int a = 0; a < t.spotCount(); a++) {
            for (int b = a + 1; b < t.spotCount(); b++) {
                best = Math.min(best, Math.hypot(t.column(a) - t.column(b), t.row(a) - t.row(b)));
            }
        }
        return best;
    }
}
