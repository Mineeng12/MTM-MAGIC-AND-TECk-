package com.magictech.rune.logic;

import java.util.Set;

/**
 * One rune: its id, the tags it provides, and the effect it has on its own. {@code ownEffect} is null when no
 * standalone effect has been designed yet. Interaction rules are registered next to the rune, not inside it, so a
 * new rune only needs its own definition and rules.
 */
public record RuneDef(String id, String name, Set<String> provides, String ownEffect) {
    public RuneDef {
        provides = Set.copyOf(provides);
    }
}
