package com.magictech.client;

import com.magictech.net.ScaleCache;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Client-only code. Only ever called through DistExecutor, so a server never loads it. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void onScale(int entityId, float scale) {
        ScaleCache.put(entityId, scale);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e != null) e.refreshDimensions();
    }

    /** Opens the Starter Book pages. Called when a player right-clicks the Starter Book. */
    public static void openStarterBook() {
        Minecraft.getInstance().setScreen(new StarterBookScreen());
    }
}
