package com.magictech.rune;

import com.magictech.rune.logic.Interpreter;
import com.magictech.rune.logic.RuneRegistry;

/**
 * The runes the game uses. The logic itself lives in rune.logic and has no Minecraft code; this class only holds
 * the one shared registry and interpreter.
 */
public final class Runes {
    public static final RuneRegistry REGISTRY = RuneRegistry.standard();
    public static final Interpreter INTERPRETER = new Interpreter(REGISTRY);

    private Runes() {}
}
