package com.magictech;

import com.magictech.net.Net;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Magic and Technology mod: TRAILER BUILD.
 * Only the parts of the design that look good on camera are in here.
 */
@Mod(MagicTechMod.MODID)
public class MagicTechMod {
    public static final String MODID = "magictech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MagicTechMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(modBus);
        modBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::init);
    }
}
