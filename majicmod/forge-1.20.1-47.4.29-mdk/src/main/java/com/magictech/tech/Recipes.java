package com.magictech.tech;

import com.magictech.essence.EssenceCarry;

import com.magictech.ModRegistry;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeHooks;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Every craft the tech machines know. Hand-written TRAILER PLACEHOLDERS, except the Electric Smelter,
 * which uses vanilla smelting recipes. Change these lists to change the machines.
 *
 * Slot 1 takes item a (and slot 2 takes item b, for two-input machines).
 */
public final class Recipes {
    private Recipes() {}

    /** Consumes aCount of a and bCount of b (b may be null), makes outCount of out. */
    public record Recipe(Item a, int aCount, @Nullable Item b, int bCount, Item out, int outCount) {}

    private static final Map<MachineKind, List<Recipe>> TABLE = new EnumMap<>(MachineKind.class);
    private static boolean built;

    /** Built on first use, so the registry objects exist by then. */
    private static void ensureBuilt() {
        if (built) return;
        built = true;

        TABLE.put(MachineKind.MACERATOR, List.of(
                new Recipe(Items.COBBLESTONE, 1, null, 0, Items.GRAVEL, 1),
                new Recipe(Items.GRAVEL, 1, null, 0, Items.SAND, 1),
                new Recipe(Items.RAW_IRON, 1, null, 0, Items.IRON_NUGGET, 3),
                new Recipe(Items.RAW_GOLD, 1, null, 0, Items.GOLD_NUGGET, 3),
                new Recipe(Items.BONE, 1, null, 0, Items.BONE_MEAL, 3)));

        TABLE.put(MachineKind.COMPRESSOR, List.of(
                press(Items.IRON_INGOT, Items.IRON_BLOCK),
                press(Items.GOLD_INGOT, Items.GOLD_BLOCK),
                press(Items.COPPER_INGOT, Items.COPPER_BLOCK),
                press(Items.DIAMOND, Items.DIAMOND_BLOCK),
                press(Items.EMERALD, Items.EMERALD_BLOCK),
                press(Items.COAL, Items.COAL_BLOCK),
                press(Items.REDSTONE, Items.REDSTONE_BLOCK),
                press(Items.LAPIS_LAZULI, Items.LAPIS_BLOCK)));

        TABLE.put(MachineKind.ALLOY_SMELTER, List.of(
                new Recipe(Items.IRON_INGOT, 1, Items.COAL, 1, ModRegistry.STEEL_INGOT.get(), 1),
                new Recipe(Items.GOLD_INGOT, 1, Items.COPPER_INGOT, 1, ModRegistry.ELECTRUM_INGOT.get(), 1)));

        TABLE.put(MachineKind.MIXER, List.of(
                new Recipe(Items.SUGAR, 1, Items.EGG, 1, Items.CAKE, 1),
                new Recipe(Items.BLAZE_POWDER, 1, Items.GUNPOWDER, 1, Items.FIRE_CHARGE, 3)));
    }

    private static Recipe press(Item ingot, Item block) {
        return new Recipe(ingot, 9, null, 0, block, 1);
    }

    /** The craft that these two input stacks would make in this machine, or null. */
    @Nullable
    public static Recipe find(Level level, MachineKind kind, ItemStack s0, ItemStack s1) {
        if (kind == MachineKind.ELECTRIC_SMELTER) {
            if (s0.isEmpty() || !s1.isEmpty()) return null;
            ItemStack out = smelt(level, s0);
            return out == null ? null : new Recipe(s0.getItem(), 1, null, 0, out.getItem(), out.getCount());
        }
        ensureBuilt();
        for (Recipe r : TABLE.getOrDefault(kind, List.of())) {
            if (s0.isEmpty() || !s0.is(r.a()) || s0.getCount() < r.aCount()) continue;
            if (r.b() == null) {
                if (!s1.isEmpty()) continue;
            } else if (s1.isEmpty() || !s1.is(r.b()) || s1.getCount() < r.bCount()) {
                continue;
            }
            return r;
        }
        return null;
    }

    /** Every craft a processor knows, in table order. JEI lists these; an empty list for kinds without a table. */
    public static List<Recipe> all(MachineKind kind) {
        ensureBuilt();
        return TABLE.getOrDefault(kind, List.of());
    }

    /** Whether a slot of this machine takes this stack. The machine screen's slots ask this. */
    public static boolean acceptsInput(Level level, MachineKind kind, int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        switch (kind.role) {
            case GENERATOR:
                if (kind == MachineKind.COMBUSTION_DYNAMO) return slot == 0 && ForgeHooks.getBurnTime(stack, null) > 0;
                if (kind == MachineKind.ESSENCE_REACTOR) return slot == 0 && EssenceCarry.isEssence(stack);
                return false;
            case PROCESSOR:
                return accepts(level, kind, slot, stack);
            case INCINERATOR:
                return slot == 0;
            default:
                return false;
        }
    }

    /** Whether a processor's input slot would take this stack (its craft list). */
    public static boolean accepts(Level level, MachineKind kind, int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (kind == MachineKind.ELECTRIC_SMELTER) return slot == 0 && smelt(level, stack) != null;
        ensureBuilt();
        for (Recipe r : TABLE.getOrDefault(kind, List.of())) {
            Item want = slot == 0 ? r.a() : r.b();
            if (want != null && stack.is(want)) return true;
        }
        return false;
    }

    @Nullable
    private static ItemStack smelt(Level level, ItemStack in) {
        ItemStack one = in.copy();
        one.setCount(1);
        Container box = new SimpleContainer(one);
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, box, level)
                .map(r -> r.getResultItem(level.registryAccess()))
                .orElse(null);
    }
}
