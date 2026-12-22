package com.magictech.rune.logic;

import java.util.Set;

/**
 * An interaction rule. When every tag in {@code needs} is available, the rule fires and makes the tag {@code makes}.
 * A needed tag comes from a rune that provides it (that rune is then used up by the rule), or from an earlier rule
 * that made it.
 */
public record Rule(String id, Set<String> needs, String makes) {
    public Rule {
        needs = Set.copyOf(needs);
        if (needs.isEmpty()) {
            throw new IllegalArgumentException("rule " + id + " needs at least one tag");
        }
    }
}
