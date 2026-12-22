package com.magictech.client;

import com.magictech.MagicTechMod;
import com.magictech.net.ScaleCache;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Draws monsters that outgrew their species bigger. (Players never change size.) */
@Mod.EventBusSubscriber(modid = MagicTechMod.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        float s = ScaleCache.get(event.getEntity().getId());
        if (s != 1.0f) {
            event.getPoseStack().pushPose();
            event.getPoseStack().scale(s, s, s);
        }
    }

    @SubscribeEvent
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        float s = ScaleCache.get(event.getEntity().getId());
        if (s != 1.0f) {
            event.getPoseStack().popPose();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ScaleCache.clear();
    }
}
