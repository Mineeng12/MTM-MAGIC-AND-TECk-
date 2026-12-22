package com.magictech.rank;

import com.magictech.net.Net;
import com.magictech.util.Fx;
import com.magictech.world.WorldProps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * All the rules about who has which rank. Server side.
 *
 * Grounded in the design doc: species base rank with occasional higher/lower individuals,
 * normal spawn cap of Gold until a Gold+ player is around, World Potential as the spawn ceiling,
 * monsters grow larger only when above their species' normal limit, rank disguises fool mobs
 * that are not above the displayed rank.
 *
 * TRAILER PLACEHOLDERS: the species table, the +1 species limit, the stat multipliers and the size curve.
 */
public final class RankLogic {
    private static final UUID HP_ID = UUID.fromString("c5a6d4f0-7b21-4e0e-9a3c-5d1f4b2a8e01");
    private static final UUID ATK_ID = UUID.fromString("c5a6d4f0-7b21-4e0e-9a3c-5d1f4b2a8e02");

    private static final Map<EntityType<?>, Rank> BASE = new HashMap<>();

    static {
        put(Rank.INFERER, EntityType.SILVERFISH, EntityType.ENDERMITE, EntityType.SLIME);
        put(Rank.IRON, EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.SKELETON,
                EntityType.ZOMBIE_VILLAGER);
        put(Rank.BRONZE, EntityType.STRAY, EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.CREEPER,
                EntityType.ZOMBIFIED_PIGLIN, EntityType.PIGLIN, EntityType.PILLAGER, EntityType.PHANTOM,
                EntityType.GUARDIAN, EntityType.HOGLIN, EntityType.VEX, EntityType.MAGMA_CUBE);
        put(Rank.SILVER, EntityType.WITCH, EntityType.VINDICATOR, EntityType.EVOKER, EntityType.ENDERMAN,
                EntityType.GHAST, EntityType.SHULKER, EntityType.ZOGLIN);
        put(Rank.GOLD, EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.RAVAGER,
                EntityType.PIGLIN_BRUTE, EntityType.ELDER_GUARDIAN);
        put(Rank.DIAMOND, EntityType.WARDEN);
    }

    private RankLogic() {}

    private static void put(Rank rank, EntityType<?>... types) {
        for (EntityType<?> t : types) BASE.put(t, rank);
    }

    // ------------------------------------------------------------------ species

    /** The rank this kind of monster normally has, or null if it should not get ranks at all. */
    @Nullable
    public static Rank baseRankFor(Entity e) {
        EntityType<?> t = e.getType();
        if (t == EntityType.WITHER || t == EntityType.ENDER_DRAGON) return null; // bosses stay vanilla
        Rank r = BASE.get(t);
        if (r != null) return r;
        return t.getCategory() == MobCategory.MONSTER ? Rank.IRON : null;
    }

    /** The highest rank this species reaches without being exceptional (placeholder: base rank + 1). */
    public static int speciesLimit(Rank base) {
        return Math.min(base.ordinal() + 1, Rank.TRANSCENDENT.ordinal());
    }

    /** Draw scale: 1.0 unless the monster is above its species limit. */
    public static float sizeScale(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof Player) return 1.0f;
        Rank base = baseRankFor(e);
        if (base == null || !RankData.hasRank(e)) return 1.0f;
        Rank r = RankData.getRank(e);
        if (r == null) return 1.0f;
        int over = r.ordinal() - speciesLimit(base);
        return over > 0 ? Math.min(2.4f, 1.0f + 0.25f * over) : 1.0f;
    }

    public static double statMultiplier(Rank r) {
        switch (r) {
            case INFERER: return 0.6;
            case IRON: return 1.0;
            case BRONZE: return 1.6;
            case SILVER: return 2.4;
            case GOLD: return 3.6;
            case DIAMOND: return 6.0;
            default: return 12.0;
        }
    }

    // ------------------------------------------------------------------ natural spawning

    /** Normal spawn ceiling: World Potential, but only Gold until a Gold+ player is nearby. */
    public static Rank naturalLimit(ServerLevel level, Entity at) {
        Rank ceiling = WorldProps.get(level).ceiling();
        if (ceiling.ordinal() <= Rank.GOLD.ordinal()) return ceiling;
        for (ServerPlayer p : level.players()) {
            Rank pr = RankData.getRank(p);
            if (pr != null && pr.ordinal() >= Rank.GOLD.ordinal() && p.distanceToSqr(at) < 128.0 * 128.0) {
                return ceiling;
            }
        }
        return Rank.GOLD;
    }

    /** Called when a monster enters the world without a rank yet. */
    public static void assignNatural(Mob mob, ServerLevel level) {
        Rank base = baseRankFor(mob);
        if (base == null) return;
        RandomSource rnd = mob.getRandom();
        int idx = base.ordinal();
        float roll = rnd.nextFloat();
        if (roll < 0.12f) idx++;          // occasionally stronger than its species
        else if (roll > 0.90f) idx--;     // occasionally weaker
        idx = Mth.clamp(idx, 0, Rank.TRANSCENDENT.ordinal());
        idx = Math.min(idx, naturalLimit(level, mob).ordinal());
        setRank(mob, Rank.byIndex(idx));
    }

    // ------------------------------------------------------------------ setting rank

    public static void setRank(Entity e, Rank r) {
        Rank old = RankData.getRank(e);
        float prevScale = sizeScale(e);
        RankData.putRank(e, r);
        if (e.level().isClientSide) return;

        if (e instanceof LivingEntity le && !(e instanceof Player)) {
            applyStats(le, r);
        }
        float scale = sizeScale(e);
        if (scale != 1.0f || prevScale != 1.0f) {
            Net.sendScale(e, scale);
        }
        e.refreshDimensions();

        if (e instanceof ServerPlayer sp && old != null && r.ordinal() > old.ordinal()) {
            breakthroughFx(sp, r);
        }
    }

    private static void applyStats(LivingEntity le, Rank r) {
        double mult = statMultiplier(r);
        AttributeInstance hp = le.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(HP_ID);
            if (mult != 1.0) {
                hp.addPermanentModifier(new AttributeModifier(HP_ID, "magictech rank health",
                        mult - 1.0, AttributeModifier.Operation.MULTIPLY_BASE));
            }
        }
        AttributeInstance atk = le.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) {
            atk.removeModifier(ATK_ID);
            double dmg = 1.0 + (mult - 1.0) * 0.5;
            if (dmg != 1.0) {
                atk.addPermanentModifier(new AttributeModifier(ATK_ID, "magictech rank damage",
                        dmg - 1.0, AttributeModifier.Operation.MULTIPLY_BASE));
            }
        }
        le.setHealth(le.getMaxHealth());
    }

    /** Spawn a monster with a chosen rank (used by /mtm spawn and the Anomaly Circle). */
    @Nullable
    public static Entity spawnRanked(ServerLevel level, EntityType<?> type, Vec3 pos, Rank rank) {
        Entity e = type.create(level);
        if (e == null) return null;
        e.moveTo(pos.x, pos.y, pos.z, level.random.nextFloat() * 360.0f, 0.0f);
        RankData.putRank(e, rank); // marked first, so the natural-spawn code leaves it alone
        if (e instanceof Mob mob) {
            // Forge asks mods to call its factory instead of Mob#finalizeSpawn directly
            ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(BlockPos.containing(pos)),
                    MobSpawnType.COMMAND, null, null);
        }
        level.addFreshEntity(e);
        setRank(e, rank);
        return e;
    }

    // ------------------------------------------------------------------ disguises

    /**
     * Doc rule: a mob is fooled by a disguise unless the mob's own rank is ABOVE the displayed rank.
     * (Hidden particles and "intelligent mobs notice a fake" are not in this trailer build.)
     */
    public static boolean isFooled(Entity viewer, Entity target) {
        int code = RankData.getDisguiseCode(target);
        if (code < 0) return false;
        Rank viewerRank = RankData.getRank(viewer);
        if (viewerRank == null) return false;
        return viewerRank.ordinal() <= code;
    }

    public static void applyDisguise(Entity target, int code, int durationTicks) {
        RankData.setDisguise(target, code, durationTicks);
        if (target instanceof LivingEntity victim && target.level() instanceof ServerLevel sl) {
            for (Mob mob : sl.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(40.0),
                    cand -> cand.getTarget() == victim)) {
                if (isFooled(mob, target)) mob.setTarget(null);
            }
        }
    }

    // ------------------------------------------------------------------ effects

    private static void breakthroughFx(ServerPlayer p, Rank r) {
        ServerLevel level = (ServerLevel) p.level();
        Fx.title(p, Fx.colored("BREAKTHROUGH", r.rgb), r.colored(), 5, 50, 20);
        level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 1.0f, 1.0f);
        Fx.shockwave(level, p.position(), r.colorAt(level.getGameTime()), 10, 2);
        if (r.ordinal() >= Rank.DIAMOND.ordinal()) {
            Fx.lightning(level, p.position());
            level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.PLAYERS, 0.6f, 1.2f);
        }
    }
}
