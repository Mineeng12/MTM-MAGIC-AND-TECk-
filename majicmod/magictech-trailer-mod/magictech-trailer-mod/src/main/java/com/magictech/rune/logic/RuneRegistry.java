package com.magictech.rune.logic;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The runes the interpreter knows, and the interaction rules they declare. Adding a rune means calling
 * {@link #add} with its definition and rules. The interpreter itself never changes.
 */
public final class RuneRegistry {
    private final Map<String, RuneDef> runes = new TreeMap<>();
    private final Map<String, Rule> rules = new TreeMap<>();

    public RuneRegistry add(RuneDef def, Rule... declared) {
        if (runes.containsKey(def.id())) {
            throw new IllegalArgumentException("rune already registered: " + def.id());
        }
        runes.put(def.id(), def);
        for (Rule r : declared) {
            if (rules.containsKey(r.id())) {
                throw new IllegalArgumentException("rule already registered: " + r.id());
            }
            rules.put(r.id(), r);
        }
        return this;
    }

    public RuneDef rune(String id) {
        return runes.get(id);
    }

    public Collection<RuneDef> runes() {
        return runes.values();
    }

    /** All rules, in id order. The interpreter relies on this order to stay deterministic. */
    public Collection<Rule> rules() {
        return rules.values();
    }

    /** The ten runes of the current design. Standalone effects are null where none has been designed yet. */
    public static RuneRegistry standard() {
        RuneRegistry r = new RuneRegistry();
        r.add(new RuneDef("explosion", "Explosion", Set.of("burst"), "explode"),
                new Rule("trap", Set.of("burst", "conceal"), "trap"));
        r.add(new RuneDef("invisibility", "Invisibility", Set.of("conceal"), "conceal"));
        r.add(new RuneDef("jump", "Jump", Set.of("jump"), "jump"),
                new Rule("launch", Set.of("jump", "speed"), "launch"));
        r.add(new RuneDef("speed", "Speed", Set.of("speed"), "speed"));
        r.add(new RuneDef("mind", "Mind", Set.of("mind"), null));
        r.add(new RuneDef("light", "Light", Set.of("light"), null),
                new Rule("disguise", Set.of("light", "mind"), "disguise"));
        r.add(new RuneDef("life", "Life", Set.of("life"), null),
                new Rule("heal", Set.of("life", "plant"), "heal"));
        r.add(new RuneDef("plant", "Plant", Set.of("plant"), null));
        r.add(new RuneDef("chaos", "Chaos", Set.of("chaos"), null),
                new Rule("anomaly", Set.of("chaos", "lightning"), "anomaly"));
        r.add(new RuneDef("lightning", "Lightning", Set.of("lightning"), "strike"));
        return r;
    }
}
