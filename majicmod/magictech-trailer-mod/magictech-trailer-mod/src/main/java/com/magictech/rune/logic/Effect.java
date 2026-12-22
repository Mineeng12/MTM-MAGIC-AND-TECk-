package com.magictech.rune.logic;

/**
 * One rune's own effect as it applies to the world. {@code WHOLE} covers the temple's whole square (the rune sits on
 * the centre spot); {@code LOCAL} covers only the area around its own spot. {@code spot} is -1 for a rune used alone.
 * {@code ownEffect} is null when that rune has no standalone effect yet.
 */
public record Effect(String runeId, String ownEffect, Scope scope, int spot) {
    public enum Scope { WHOLE, LOCAL }
}
