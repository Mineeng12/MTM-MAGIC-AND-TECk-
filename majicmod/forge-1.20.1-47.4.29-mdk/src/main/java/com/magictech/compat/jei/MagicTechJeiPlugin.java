package com.magictech.compat.jei;

import com.magictech.MagicTechMod;
import com.magictech.ModRegistry;
import com.magictech.tech.MachineKind;
import com.magictech.tech.Recipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;

/**
 * JEI (Just Enough Items) support. JEI is optional: this class is only loaded when JEI is installed,
 * so the mod runs the same without it.
 *
 * Shows the processor recipes from {@link Recipes} on their own JEI pages, with the machine as the catalyst
 * (the block that makes them). The Electric Smelter is a catalyst on JEI's furnace page, since it smelts vanilla recipes.
 */
@JeiPlugin
public class MagicTechJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(MagicTechMod.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        for (MachineKind kind : MachineRecipeCategory.KINDS) {
            registration.addRecipeCategories(new MachineRecipeCategory(gui, kind));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (MachineKind kind : MachineRecipeCategory.KINDS) {
            registration.addRecipes(MachineRecipeCategory.TYPES.get(kind), Recipes.all(kind));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineKind kind : MachineRecipeCategory.KINDS) {
            registration.addRecipeCatalyst(ModRegistry.MACHINE_ITEMS.get(kind).get(), MachineRecipeCategory.TYPES.get(kind));
        }
        registration.addRecipeCatalyst(ModRegistry.MACHINE_ITEMS.get(MachineKind.ELECTRIC_SMELTER).get(), RecipeTypes.SMELTING);
    }
}
