package com.magictech.book;

import com.magictech.MagicTechMod;
import com.magictech.ModRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives each player one Starter Book the first time they join. The flag lives in the player's own data,
 * so it survives logging out, and it is copied across when the player dies or comes back from The End.
 */
@Mod.EventBusSubscriber(modid = MagicTechMod.MODID)
public final class StarterBook {
    private static final String KEY = "magictech_starter_book_given";

    private StarterBook() {}

    public static boolean hasReceived(ServerPlayer p) {
        return p.getPersistentData().getBoolean(KEY);
    }

    /** Puts a Starter Book in the player's inventory (or at their feet if it is full) and remembers it. */
    public static void give(ServerPlayer p) {
        ItemStack book = new ItemStack(ModRegistry.STARTER_BOOK.get());
        if (!p.getInventory().add(book)) p.drop(book, false);
        p.getPersistentData().putBoolean(KEY, true);
    }

    /** Clears the flag, so the player gets a book again on their next join. */
    public static void reset(ServerPlayer p) {
        p.getPersistentData().remove(KEY);
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !hasReceived(p)) {
            give(p);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().getBoolean(KEY)) {
            event.getEntity().getPersistentData().putBoolean(KEY, true);
        }
    }

    /** The text checks plus the paginator's self-test. Every line starts with PASS or FAIL. */
    public static List<String> check() {
        List<String> out = new ArrayList<>(StarterBookContent.check());
        out.addAll(Paginator.selfCheck());
        return out;
    }
}
