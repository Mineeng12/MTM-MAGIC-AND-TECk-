package com.magictech.rune;

import com.magictech.rune.logic.Behaviour;
import com.magictech.rune.logic.Placement;
import com.magictech.rune.logic.Temple;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The five scrolls. Each scroll is one temple: the rune spots a player must draw, the spots that take a Mana
 * Accumulator, the mana the circle costs and the behaviour its runes make together.
 *
 * Every scroll uses the centre spot, either for a Mana Accumulator or for a rune. The Anomaly Circle takes two
 * accumulators on the outer ring instead, because it costs more mana.
 *
 * Pure Java: no Minecraft imports, so the designs are checked by {@link ScrollCheck} outside the game.
 * Mana costs and effects are TRAILER PLACEHOLDERS.
 */
public final class Diagram {
    /** Score needed to recognise a drawing. */
    public static final int PASS_PERCENT = 80;

    public final String id;
    public final String name;
    public final int manaCost;
    public final Temple.Size size;
    public final Temple temple;
    /** The rune each spot must hold, by spot number. */
    public final Map<Integer, String> runes;
    /** The spots that hold a Mana Accumulator instead of a rune, in spot order. */
    public final List<Integer> accumulators;
    /** The behaviour the runes make when they are drawn correctly. */
    public final Behaviour behaviour;

    private Diagram(String id, String name, int manaCost, Temple.Size size, Map<Integer, String> runes,
                    List<Integer> accumulators, Behaviour behaviour) {
        this.id = id;
        this.name = name;
        this.manaCost = manaCost;
        this.size = size;
        this.temple = Temple.of(size);
        this.runes = Collections.unmodifiableMap(new TreeMap<>(runes));
        this.accumulators = List.copyOf(accumulators);
        this.behaviour = behaviour;
    }

    /** Spot 1 (east) and spot 3 (west) hold the two runes; the accumulator sits on the centre. */
    public static final Diagram TRAP = new Diagram("trap", "Trap Diagram", 200, Temple.Size.SMALL,
            Map.of(1, "explosion", 3, "invisibility"), List.of(0), Behaviour.TRAP);

    public static final Diagram LAUNCH = new Diagram("launch", "Launch Circle", 150, Temple.Size.SMALL,
            Map.of(1, "jump", 3, "speed"), List.of(0), Behaviour.LAUNCH);

    public static final Diagram DISGUISE = new Diagram("disguise", "Disguise Circle", 300, Temple.Size.MEDIUM,
            Map.of(1, "light", 5, "mind"), List.of(0), Behaviour.DISGUISE);

    public static final Diagram HEALING = new Diagram("healing", "Healing Ring", 250, Temple.Size.MEDIUM,
            Map.of(1, "life", 5, "plant"), List.of(0), Behaviour.HEALING);

    /** The centre holds a rune; two accumulators on the outer ring (spots 1 and 8, opposite each other) hold the mana. */
    public static final Diagram ANOMALY = new Diagram("anomaly", "Anomaly Circle", 800, Temple.Size.LARGE,
            Map.of(0, "chaos", 4, "lightning"), List.of(1, 8), Behaviour.ANOMALY);

    /** Smallest first. The order is also the order of the scrolls in the Rune Book. */
    public static final List<Diagram> ALL = List.of(TRAP, LAUNCH, DISGUISE, HEALING, ANOMALY);

    /** The scroll with this id, or null if there is none. */
    public static Diagram byId(String id) {
        for (Diagram d : ALL) {
            if (d.id.equals(id)) return d;
        }
        return null;
    }

    /** Whether a spot takes a Mana Accumulator instead of a rune. */
    public boolean isAccumulator(int spot) {
        return accumulators.contains(spot);
    }

    /**
     * The score for the runes placed, 0 to 100. A rune on its right spot adds one; a rune on a wrong spot, or the wrong
     * rune, takes one away. The total is divided by the number of runes the scroll needs.
     */
    public int score(Map<Integer, String> placed) {
        int right = 0;
        int wrong = 0;
        for (Map.Entry<Integer, String> e : placed.entrySet()) {
            if (e.getValue().equals(runes.get(e.getKey()))) right++;
            else wrong++;
        }
        return Math.max(0, right - wrong) * 100 / runes.size();
    }

    /** The placed runes in the form the interpreter reads. */
    public static List<Placement> placements(Map<Integer, String> placed) {
        List<Placement> out = new ArrayList<>();
        for (Map.Entry<Integer, String> e : placed.entrySet()) {
            out.add(new Placement(e.getKey(), e.getValue()));
        }
        return out;
    }

    /** Text form of a set of runes for saving, for example "1:explosion;3:invisibility". */
    public static String encode(Map<Integer, String> placed) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : new TreeMap<>(placed).entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        return sb.toString();
    }

    /** Reads what {@link #encode} wrote. Anything that does not parse is skipped. */
    public static Map<Integer, String> decode(String text) {
        Map<Integer, String> out = new TreeMap<>();
        for (String part : text.split(";")) {
            int colon = part.indexOf(':');
            if (colon <= 0) continue;
            try {
                out.put(Integer.parseInt(part.substring(0, colon)), part.substring(colon + 1));
            } catch (NumberFormatException ignored) {
                // not a spot number: skip it
            }
        }
        return out;
    }
}
