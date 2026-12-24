package com.magictech.rune;

import com.magictech.rune.logic.Result;
import com.magictech.rune.logic.Temple;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Checks the five scroll designs: each one must have a legal layout, must make its own behaviour through the
 * interpreter, and must score itself as the design says. The in-game check command runs this next to RuneSelfCheck.
 * Each line starts with PASS or FAIL.
 */
public final class ScrollCheck {
    private final List<String> lines = new ArrayList<>();
    private int total;
    private int failed;

    private ScrollCheck() {
    }

    public static List<String> run() {
        ScrollCheck c = new ScrollCheck();
        c.check("there are five scrolls", Diagram.ALL.size() == 5, "has " + Diagram.ALL.size());
        for (Diagram d : Diagram.ALL) {
            c.checkLayout(d);
            c.checkDesign(d);
            c.checkScoring(d);
        }
        c.checkStorage();
        c.lines.add(c.total + " scroll checks, " + c.failed + " failed");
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

    private void checkLayout(Diagram d) {
        Temple t = d.temple;
        String label = d.name + " (" + d.size.width + "x" + d.size.width + ")";
        check(label + " has at least 2 runes and an accumulator", d.runes.size() >= 2 && !d.accumulators.isEmpty(),
                "runes " + d.runes.size() + ", accumulators " + d.accumulators.size());

        boolean onSpots = true;
        boolean separate = true;
        boolean known = true;
        for (int s : d.accumulators) {
            if (s < 0 || s >= t.spotCount()) onSpots = false;
        }
        for (Map.Entry<Integer, String> e : d.runes.entrySet()) {
            int s = e.getKey();
            if (s < 0 || s >= t.spotCount()) onSpots = false;
            if (d.accumulators.contains(s)) separate = false;
            if (Runes.REGISTRY.rune(e.getValue()) == null) known = false;
        }
        check(label + " uses only spots of its temple", onSpots, "a spot is outside the temple");
        check(label + " keeps runes and accumulators on separate spots", separate, "a spot is both");
        check(label + " uses the centre spot", d.runes.containsKey(0) || d.accumulators.contains(0), "centre is free");
        check(label + " uses only known runes", known, "an unknown rune");
    }

    private void checkDesign(Diagram d) {
        Result r = Runes.INTERPRETER.interpret(d.temple, Diagram.placements(d.runes));
        check(d.name + " runes make " + d.behaviour, r.status() == Result.Status.COMPOSED
                && r.behaviours().equals(List.of(d.behaviour)) && r.effects().isEmpty(), r.summary());
    }

    private void checkScoring(Diagram d) {
        check(d.name + " scores 100 when drawn exactly", d.score(d.runes) == 100, "scores " + d.score(d.runes));

        Map<Integer, String> missing = new TreeMap<>(d.runes);
        missing.remove(missing.keySet().iterator().next());
        check(d.name + " fails with a rune missing", d.score(missing) < Diagram.PASS_PERCENT,
                "scores " + d.score(missing));

        int first = d.runes.keySet().iterator().next();
        Map<Integer, String> wrongRune = new TreeMap<>(d.runes);
        wrongRune.put(first, "speed".equals(d.runes.get(first)) ? "mind" : "speed");
        check(d.name + " fails with a wrong rune on a spot", d.score(wrongRune) < Diagram.PASS_PERCENT,
                "scores " + d.score(wrongRune));

        int free = -1;
        for (int s = 0; s < d.temple.spotCount() && free < 0; s++) {
            if (!d.runes.containsKey(s) && !d.isAccumulator(s)) free = s;
        }
        Map<Integer, String> extra = new TreeMap<>(d.runes);
        extra.put(free, "speed");
        check(d.name + " fails with an extra rune", d.score(extra) < Diagram.PASS_PERCENT,
                "scores " + d.score(extra));
    }

    private void checkStorage() {
        for (Diagram d : Diagram.ALL) {
            check("'" + d.id + "' is found by its id", Diagram.byId(d.id) == d, "not found");
            Map<Integer, String> back = Diagram.decode(Diagram.encode(d.runes));
            check("'" + d.id + "' saved runes read back unchanged", back.equals(d.runes), "read back " + back);
        }
        Map<Integer, String> messy = Diagram.decode("1:explosion;x:y;;3");
        check("bad saved text is skipped", messy.equals(Map.of(1, "explosion")), "read " + messy);
    }
}
