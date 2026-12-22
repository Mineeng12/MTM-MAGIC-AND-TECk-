package com.magictech.essence;

import com.magictech.MagicTechMod;
import com.magictech.ModRegistry;
import com.magictech.item.EssenceItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A player can hold at most {@link #MAX_HELD} essences. An essence is an essence item (one per essence, 30 in all)
 * or an Essence Orb; they count together, in the inventory and off-hand.
 *  Pickup: an essence that would go over the limit stays on the ground.
 *  Anything else (commands, creative inventory, moving items): every 10 ticks the extra is dropped at your feet.
 */
@Mod.EventBusSubscriber(modid = MagicTechMod.MODID)
public final class EssenceCarry {
    public static final int MAX_HELD = 4;

    private EssenceCarry() {}

    /** An essence item or an Essence Orb. */
    public static boolean isEssence(ItemStack s) {
        return s.getItem() instanceof EssenceItem || s.is(ModRegistry.ESSENCE_ORB.get());
    }

    public static int held(Player p) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (ItemStack s : inv.items) {
            if (isEssence(s)) n += s.getCount();
        }
        for (ItemStack s : inv.offhand) {
            if (isEssence(s)) n += s.getCount();
        }
        return n;
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        ItemStack picked = event.getItem().getItem();
        if (!isEssence(picked)) return;
        Player p = event.getEntity();
        if (held(p) + picked.getCount() > MAX_HELD) {
            event.setCanceled(true);
            // touching the item is checked every tick, so show the message only now and then
            if (p.tickCount % 40 == 0) {
                p.displayClientMessage(Component.literal("You can only hold " + MAX_HELD + " essences."), true);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer sp)) return;
        if (sp.tickCount % 10 != 0) return;
        int excess = held(sp) - MAX_HELD;
        if (excess <= 0) return;

        Inventory inv = sp.getInventory();
        for (ItemStack s : inv.items) {
            excess = dropExcess(sp, s, excess);
        }
        for (ItemStack s : inv.offhand) {
            excess = dropExcess(sp, s, excess);
        }
        sp.displayClientMessage(Component.literal("You can only hold " + MAX_HELD + " essences. The rest were dropped."), true);
    }

    /** Drops up to {@code excess} essences from this stack at the player's feet. Returns what is still to drop. */
    private static int dropExcess(ServerPlayer p, ItemStack s, int excess) {
        if (excess <= 0 || !isEssence(s)) return excess;
        int take = Math.min(excess, s.getCount());
        p.drop(s.split(take), false);
        return excess - take;
    }
}
