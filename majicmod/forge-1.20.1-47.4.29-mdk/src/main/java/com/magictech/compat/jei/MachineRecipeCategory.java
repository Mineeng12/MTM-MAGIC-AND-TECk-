package com.magictech.compat.jei;

import com.magictech.MagicTechMod;
import com.magictech.ModRegistry;
import com.magictech.tech.MachineKind;
import com.magictech.tech.Recipes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One JEI page per processor: inputs on the left, the arrow, the output on the right.
 * The machine itself is the catalyst (see MagicTechJeiPlugin). Client only; JEI runs on the client.
 */
public final class MachineRecipeCategory implements IRecipeCategory<Recipes.Recipe> {
    /** The processors that get a JEI page. The Electric Smelter uses vanilla smelting, so JEI's furnace page covers it. */
    public static final List<MachineKind> KINDS = List.of(
            MachineKind.MACERATOR, MachineKind.COMPRESSOR, MachineKind.ALLOY_SMELTER, MachineKind.MIXER);

    public static final Map<MachineKind, RecipeType<Recipes.Recipe>> TYPES = new EnumMap<>(MachineKind.class);

    static {
        for (MachineKind kind : KINDS) {
            TYPES.put(kind, RecipeType.create(MagicTechMod.MODID, kind.id, Recipes.Recipe.class));
        }
    }

    private static final int WIDTH = 88;
    private static final int HEIGHT = 46;

    private final MachineKind kind;
    private final RecipeType<Recipes.Recipe> type;
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawableStatic arrow;

    public MachineRecipeCategory(IGuiHelper gui, MachineKind kind) {
        this.kind = kind;
        this.type = TYPES.get(kind);
        this.background = gui.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.MACHINE_ITEMS.get(kind).get()));
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public RecipeType<Recipes.Recipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.literal(kind.display + ": " + kind.rate + " E/tick, " + kind.time + " ticks per craft");
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipes.Recipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 4, 4)
                .setStandardSlotBackground()
                .addItemStack(new ItemStack(recipe.a(), recipe.aCount()));
        if (recipe.b() != null) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 26)
                    .setStandardSlotBackground()
                    .addItemStack(new ItemStack(recipe.b(), recipe.bCount()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 64, 14)
                .setOutputSlotBackground()
                .addItemStack(new ItemStack(recipe.out(), recipe.outCount()));
    }

    @Override
    public void draw(Recipes.Recipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        arrow.draw(guiGraphics, 28, 14);
    }
}
