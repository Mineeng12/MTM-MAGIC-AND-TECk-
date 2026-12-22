package com.magictech.item;

import com.magictech.essence.Essence;
import com.magictech.essence.EssenceFx;
import net.minecraft.network.chat.Component;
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
 * One item per essence (30 in all). Right-click to attune to that essence; the item is used up.
 * A player can carry at most {@code EssenceCarry.MAX_HELD} essence items at once.
 */
public class EssenceItem extends Item {
    public final Essence essence;

    public EssenceItem(Essence essence, Properties properties) {
        super(properties.stacksTo(1));
        this.essence = essence;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            boolean absorbed = EssenceFx.tryAwaken(sp, essence);
            if (absorbed && !player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal(essence.category.display + (essence.special ? " - special" : "")));
        tooltip.add(Component.literal("Right-click to attune to " + essence.display + "."));
    }
}
