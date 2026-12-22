package com.magictech.rune.logic;

import java.util.List;
import java.util.stream.Collectors;

/**
 * What the interpreter made of one set of placed runes.
 *
 * INVALID: the diagram was refused, and {@code reason} says why.
 * COMPOSED: at least one rule fired. {@code behaviours} says what the diagram does, {@code composedScope} and
 * {@code composedAnchor} say where, and {@code effects} lists runes no rule used, which keep their own effect.
 * FALLBACK: no rule fired, so every rune keeps its own effect.
 * INDEPENDENT: one rune used on its own.
 */
public record Result(
        Status status,
        String reason,
        List<Behaviour> behaviours,
        Effect.Scope composedScope,
        int composedAnchor,
        List<Effect> effects,
        List<String> steps) {

    public enum Status { INVALID, COMPOSED, FALLBACK, INDEPENDENT }

    public static Result invalid(String reason) {
        return new Result(Status.INVALID, reason, List.of(), null, -1, List.of(), List.of());
    }

    /** A stable, readable description. The same input always gives the same text. */
    public String summary() {
        StringBuilder sb = new StringBuilder("status ").append(status);
        if (status == Status.INVALID) {
            return sb.append(": ").append(reason).toString();
        }
        if (!behaviours.isEmpty()) {
            sb.append("\nbehaviours ").append(behaviours.stream().map(Enum::name).collect(Collectors.joining(", ")));
            sb.append("\ncomposed ").append(composedScope).append(" anchor ").append(composedAnchor);
        }
        for (Effect e : effects) {
            sb.append("\neffect ").append(e.runeId()).append(' ')
                    .append(e.ownEffect() == null ? "none yet" : e.ownEffect())
                    .append(' ').append(e.scope()).append(" spot ").append(e.spot());
        }
        for (String s : steps) {
            sb.append("\nstep ").append(s);
        }
        return sb.toString();
    }
}
