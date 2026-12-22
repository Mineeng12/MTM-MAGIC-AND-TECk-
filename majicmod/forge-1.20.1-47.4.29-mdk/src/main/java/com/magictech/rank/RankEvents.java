package com.magictech.rank;

import com.magictech.MagicTechMod;
import com.magictech.net.Net;
import com.magictech.net.ScaleCache;
import com.magictech.rune.DiagramManager;
import com.magictech.util.Tasks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

/** All the gameplay hooks (Forge event bus). */
@Mod.EventBusSubscriber(modid = MagicTechMod.MODID)
public final class RankEvents {
    private RankEvents() {}

    /** A monster enters the world with no rank: give it one. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity e = event.getEntity();
        if (e instanceof Mob mob && !RankData.hasRank(mob)) {
            RankLogic.assignNatural(mob, level);
        }
    }

    /** Draw the aura (server sends the particles) for players and ranked monsters. */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide) return;
        if (e.tickCount % 2 != 0) return;
        if (!(e.level() instanceof ServerLevel level)) return;
        if (e instanceof Player p) {
            if (p.isSpectator()) return;
        } else if (!RankData.hasRank(e)) {
            return;
        }
        if (!e.isAlive()) return;
        Rank shown = RankData.displayedRank(e);
        if (shown == null) return; // particles hidden by a disguise
        RankParticles.emit(level, e, shown);
    }

    /** Rank disguise: a fooled mob never picks the disguised player as a target. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof Player target && RankLogic.isFooled(event.getEntity(), target)) {
            event.setNewTarget(null);
        }
    }

    /** Monsters above their species limit get a bigger hitbox (the client draws them bigger). */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        Entity e = event.getEntity();
        if (!(e instanceof LivingEntity) || e instanceof Player) return;
        Level level = e.level();
        float scale;
        if (level != null && level.isClientSide) {
            scale = ScaleCache.get(e.getId());
        } else {
            scale = RankLogic.sizeScale(e);
        }
        if (scale != 1.0f) {
            event.setNewSize(event.getNewSize().scale(scale), true);
        }
    }

    /** A player starts seeing a monster that is already big. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Entity target = event.getTarget();
        float scale = RankLogic.sizeScale(target);
        if (scale != 1.0f) {
            Net.sendScaleTo(sp, target, scale);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) {
            ScaleCache.remove(event.getEntity().getId());
        }
    }

    /** Players keep their rank and essences after dying. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag oldTag = event.getOriginal().getPersistentData();
        CompoundTag newTag = event.getEntity().getPersistentData();
        for (String key : new String[]{RankData.K_RANK, RankData.K_ESS}) {
            Tag value = oldTag.get(key);
            if (value != null) newTag.put(key, value.copy());
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Tasks.tick();
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            DiagramManager.tick(ServerLifecycleHooks.getCurrentServer());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Tasks.clear();
        DiagramManager.clearAll();
    }
}
