package com.magictech.item;

import com.magictech.essence.Essence;
import com.magictech.essence.EssenceFx;
import com.magictech.essence.EssenceRoller;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Right-click to awaken an essence.
 * An orb that spawned (see /mtm essence spawn) already holds its essence in the TAG key.
 * Otherwise the roll is weighted by what is around you when you use it.
 */
public class EssenceOrbItem extends Item {
    /** NBT key for an essence rolled when the orb spawned. */
    public static final String TAG = "Essence";

    public EssenceOrbItem(Properties properties) {
        super(properties);
    }

    /** The essence this orb already holds, or null if it was not rolled at spawn. */
    public static Essence storedEssence(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains(TAG)) return null;
        try {
            return Essence.valueOf(stack.getTag().getString(TAG));
        } catch (IllegalArgumentException bad) {
            return null;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Essence e = storedEssence(stack);
        if (e != null) tooltip.add(Component.literal("Essence: " + e.display));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            Essence e = storedEssence(stack);
            if (e == null) e = EssenceRoller.roll(sl, sp.blockPosition(), sp.getRandom());
            boolean absorbed = EssenceFx.tryAwaken(sp, e);
            if (absorbed && !player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
