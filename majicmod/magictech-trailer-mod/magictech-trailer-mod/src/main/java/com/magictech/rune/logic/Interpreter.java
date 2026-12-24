package com.magictech.rune.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The rune interpreter. It reads the placed runes and their spots, then fires every rule whose needed tags are
 * available. Rules are tried in id order and runes are picked in spot order, so the result never depends on the
 * order the runes were given in.
 *
 * - A fired rule uses up the runes that supplied its tags and makes its behaviour.
 * - A rune that no rule used, or any rune in an unsupported combination, keeps its own effect over the whole temple.
 * - A diagram with fewer than 2 runes, a spot outside the temple, two runes on one spot or an unknown rune is INVALID.
 *
 * No randomness, no AI, no timing: identical input always gives identical output.
 */
public final class Interpreter {
    private final RuneRegistry registry;

    public Interpreter(RuneRegistry registry) {
        this.registry = registry;
    }

    public Result interpret(Temple temple, Collection<Placement> placements) {
        List<Placement> ps = new ArrayList<>(placements);
        ps.sort(Comparator.comparingInt(Placement::spot));

        Set<Integer> seen = new HashSet<>();
        for (Placement p : ps) {
            if (p.spot() < 0 || p.spot() >= temple.spotCount()) {
                return Result.invalid("spot " + p.spot() + " is not a rune spot of this temple");
            }
            if (!seen.add(p.spot())) {
                return Result.invalid("spot " + p.spot() + " already holds a rune");
            }
            if (registry.rune(p.runeId()) == null) {
                return Result.invalid("unknown rune " + p.runeId());
            }
        }
        if (ps.size() < 2) {
            return Result.invalid("a diagram needs at least 2 runes");
        }

        boolean[] used = new boolean[ps.size()];
        Set<String> made = new TreeSet<>();
        Set<String> fired = new TreeSet<>();
        List<String> steps = new ArrayList<>();

        boolean progress = true;
        while (progress) {
            progress = false;
            for (Rule rule : registry.rules()) {
                if (fired.contains(rule.id())) continue;

                List<Integer> picks = new ArrayList<>();
                List<String> parts = new ArrayList<>();
                boolean ready = true;
                for (String need : new TreeSet<>(rule.needs())) {
                    if (made.contains(need)) {
                        parts.add(need);
                        continue;
                    }
                    int pick = -1;
                    for (int i = 0; i < ps.size() && pick < 0; i++) {
                        if (used[i] || picks.contains(i)) continue;
                        if (registry.rune(ps.get(i).runeId()).provides().contains(need)) {
                            pick = i;
                        }
                    }
                    if (pick < 0) {
                        ready = false;
                        break;
                    }
                    picks.add(pick);
                    parts.add(need + "@" + ps.get(pick).spot());
                }
                if (!ready) continue;

                for (int i : picks) used[i] = true;
                made.add(rule.makes());
                fired.add(rule.id());
                steps.add(rule.id() + ": " + String.join(" + ", parts) + " -> " + rule.makes());
                progress = true;
            }
        }

        List<Behaviour> behaviours = new ArrayList<>();
        for (String tag : made) {
            Behaviour b = Behaviour.byTag(tag);
            if (b != null) behaviours.add(b);
        }

        if (behaviours.isEmpty()) {
            List<Effect> own = new ArrayList<>();
            for (Placement p : ps) own.add(wholeEffect(p));
            steps.add("no rule matched, so each rune keeps its own effect");
            return new Result(Result.Status.FALLBACK, "", List.of(), null, -1, own, steps);
        }

        List<Integer> consumedSpots = new ArrayList<>();
        List<Effect> leftovers = new ArrayList<>();
        for (int i = 0; i < ps.size(); i++) {
            if (used[i]) {
                consumedSpots.add(ps.get(i).spot());
            } else {
                leftovers.add(wholeEffect(ps.get(i)));
            }
        }
        int anchor = consumedSpots.isEmpty() ? -1 : consumedSpots.get(0);
        return new Result(Result.Status.COMPOSED, "", behaviours, scopeOf(temple, consumedSpots),
                anchor, leftovers, steps);
    }

    /** One rune used on its own, as the Rune Book's single-rune use will need it. */
    public Result interpretSingle(String runeId) {
        RuneDef def = registry.rune(runeId);
        if (def == null) {
            return Result.invalid("unknown rune " + runeId);
        }
        Effect e = new Effect(def.id(), def.ownEffect(), Effect.Scope.LOCAL, -1);
        return new Result(Result.Status.INDEPENDENT, "", List.of(), null, -1, List.of(e),
                List.of(def.id() + " used on its own"));
    }

    /** A rune that keeps its own effect in an unsupported combination works over the whole temple. */
    private Effect wholeEffect(Placement p) {
        RuneDef def = registry.rune(p.runeId());
        return new Effect(def.id(), def.ownEffect(), Effect.Scope.WHOLE, p.spot());
    }

    /** WHOLE when the centre spot is involved, otherwise LOCAL. This is how the position of a rune changes its effect. */
    private static Effect.Scope scopeOf(Temple temple, Collection<Integer> spots) {
        for (int s : spots) {
            if (temple.isCentre(s)) return Effect.Scope.WHOLE;
        }
        return Effect.Scope.LOCAL;
    }
}
