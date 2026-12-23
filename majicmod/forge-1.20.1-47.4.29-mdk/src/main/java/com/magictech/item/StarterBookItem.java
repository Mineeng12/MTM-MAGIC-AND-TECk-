package com.magictech.item;

import com.magictech.client.ClientHooks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * The Starter Book. Right-click it to read the guide. The pages are a client screen (ClientHooks.openStarterBook),
 * so the server never loads any screen code.
 */
public class StarterBookItem extends Item {
    public StarterBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openStarterBook());
        }
        return InteractionResultHolder.sidedSuccess(book, level.isClientSide);
    }
}
