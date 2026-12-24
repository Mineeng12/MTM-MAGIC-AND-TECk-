package com.magictech.block;

import com.magictech.ModRegistry;
import com.magictech.rank.Rank;
import com.magictech.rank.RankData;
import com.magictech.rank.RankLogic;
import com.magictech.rune.Diagram;
import com.magictech.rune.DiagramManager;
import com.magictech.rune.Layout;
import com.magictech.rune.Runes;
import com.magictech.rune.logic.Behaviour;
import com.magictech.rune.logic.Result;
import com.magictech.util.Fx;
import com.magictech.world.WorldProps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The brain of the rune system in this trailer build.
 *
 * 1. It slowly collects mana (faster with a higher World Magic Level).
 * 2. A temple is recognised when the runes drawn on it score 80% or more (see DiagramManager and Diagram.score).
 *    The accumulator placed on an accumulator spot binds to it and keeps the runes it was bound with. A circle with two
 *    accumulators (Anomaly) binds each one; the first bound accumulator runs the circle.
 * 3. The runes go through the interpreter (Runes.INTERPRETER), which gives the behaviour the scroll is for.
 * 4. When the accumulators hold enough mana together, the behaviour runs:
 *      TRAP     - arms (the accumulator is hidden) and explodes when anything but its owner steps inside, one use.
 *      DISGUISE - toss an ingot into the circle while standing in it: your rank particles show that rank for 5 minutes.
 *      ANOMALY  - toss a monster item into the circle: after a countdown a Diamond-rank monster tears through, one use.
 *      LAUNCH   - stand in the circle: everything inside is thrown up every second (armed once, mana paid once).
 *      HEALING  - stand in the ring: players inside get regeneration every two seconds (armed once).
 *
 * Mana costs, items and durations are TRAILER PLACEHOLDERS.
 */
public class ManaAccumulatorBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1000;
    private static final int DISGUISE_TICKS = 6000;
    private static final int ANOMALY_COUNTDOWN = 100;
    private static final int SPIRAL_TICKS = 60;

    /** Item thrown into the Disguise Circle -> rank to display (or hidden). */
    private static final Map<Item, Integer> DISGUISE_ITEMS = new HashMap<>();
    /** Item thrown into the Anomaly Circle -> monster that tears through. */
    private static final Map<Item, EntityType<?>> SPECIES_ITEMS = new HashMap<>();

    static {
        DISGUISE_ITEMS.put(Items.IRON_INGOT, Rank.IRON.ordinal());
        DISGUISE_ITEMS.put(Items.COPPER_INGOT, Rank.BRONZE.ordinal());
        DISGUISE_ITEMS.put(Items.QUARTZ, Rank.SILVER.ordinal());
        DISGUISE_ITEMS.put(Items.GOLD_INGOT, Rank.GOLD.ordinal());
        DISGUISE_ITEMS.put(Items.DIAMOND, Rank.DIAMOND.ordinal());
        DISGUISE_ITEMS.put(Items.NETHER_STAR, Rank.TRANSCENDENT.ordinal());
        DISGUISE_ITEMS.put(Items.INK_SAC, RankData.DIS_HIDDEN);

        SPECIES_ITEMS.put(Items.ROTTEN_FLESH, EntityType.ZOMBIE);
        SPECIES_ITEMS.put(Items.BONE, EntityType.SKELETON);
        SPECIES_ITEMS.put(Items.GUNPOWDER, EntityType.CREEPER);
        SPECIES_ITEMS.put(Items.SPIDER_EYE, EntityType.SPIDER);
        SPECIES_ITEMS.put(Items.ENDER_PEARL, EntityType.ENDERMAN);
        SPECIES_ITEMS.put(Items.BLAZE_ROD, EntityType.BLAZE);
        SPECIES_ITEMS.put(Items.WITHER_SKELETON_SKULL, EntityType.WITHER_SKELETON);
    }

    private int mana;
    /** The bound drawing (a scroll id), or "" when this accumulator is not bound. */
    private String diagramId = "";
    /** The spot this accumulator sits on in the bound temple, or -1. */
    private int spot = -1;
    /** The runes of the bound temple, by spot. */
    private Map<Integer, String> runes = new TreeMap<>();
    private boolean armed;
    private int countdown;
    private int fxTicks;
    private int fxColor = 0xFFFFFF;
    private String species = "";
    @Nullable
    private UUID owner;
    private int age;

    public ManaAccumulatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MANA_ACCUMULATOR_BE.get(), pos, state);
    }

    // ------------------------------------------------------------------ small public API

    public void setOwner(UUID id) {
        this.owner = id;
        setChanged();
    }

    public void fill() {
        this.mana = CAPACITY;
        setChanged();
        if (level instanceof ServerLevel sl) refreshCharge(sl, getBlockPos());
    }

    public Component describe() {
        Diagram d = diagram();
        String what = d == null ? "no drawing" : d.name + (armed ? " (armed)" : "");
        return Component.literal("Mana " + mana + " / " + CAPACITY + "   |   " + what);
    }

    /** Whether this accumulator is bound to the given drawing on the given spot. */
    public boolean isBound(String id, int slot) {
        return diagramId.equals(id) && spot == slot;
    }

    @Nullable
    private Diagram diagram() {
        return diagramId.isEmpty() ? null : Diagram.byId(diagramId);
    }

    // ------------------------------------------------------------------ ticking

    public static void serverTick(Level level, BlockPos pos, BlockState state, ManaAccumulatorBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        age++;

        // 1. collect mana from the environment
        if (age % 20 == 0 && mana < CAPACITY) {
            mana = Math.min(CAPACITY, mana + WorldProps.get(level).manaPerSecond());
            setChanged();
            refreshCharge(level, pos);
        }

        // 2. look for a recognised temple
        Diagram d = diagram();
        if (d != null && spot < 0) {
            clearBinding(level); // a binding from an older save, with no spot: drop it
            d = null;
        }
        if (d == null) {
            if (age % 20 == 7) tryBind(level, pos);
            return;
        }
        BlockPos anchor = Layout.anchorOf(d, pos, spot);
        List<ManaAccumulatorBlockEntity> here = boundMembers(level, d, anchor);
        // Only the first bound accumulator of a temple runs it, so a two-accumulator circle acts once.
        if (here.isEmpty() || here.get(0) != this) return;
        if (here.size() < d.accumulators.size()) {
            if (age % 60 == 0) {
                broadcast(level, pos, Component.literal(d.name + " needs " + d.accumulators.size()
                        + " mana accumulators (" + here.size() + " placed)."));
            }
            return;
        }

        // 3. run its effect
        if (age % 10 == 0 && !(d.behaviour == Behaviour.TRAP && armed)) {
            DiagramManager.showRunes(level, d, anchor, runes);
        }
        switch (d.behaviour) {
            case TRAP -> tickTrap(level, pos, d, anchor, here);
            case DISGUISE -> tickDisguise(level, pos, d, anchor, here);
            case ANOMALY -> tickAnomaly(level, pos, d, anchor, here);
            case LAUNCH -> {
                if (arm(level, pos, d, here, "Launch circle charged. Stand in it.")) tickLaunch(level, pos, d, anchor);
            }
            case HEALING -> {
                if (arm(level, pos, d, here, "Healing ring charged. Stand in it.")) tickHealing(level, pos, d, anchor);
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ recognising a temple

    private void tryBind(ServerLevel level, BlockPos pos) {
        DiagramManager.Session s = DiagramManager.drawingAt(level, pos);
        if (s == null) {
            if (age % 60 == 7) {
                broadcast(level, pos, Component.literal("Project a scroll on the ground and draw its runes from memory first."));
            }
            return;
        }
        Diagram d = s.diagram;
        List<ManaAccumulatorBlockEntity> already = boundMembers(level, d, s.anchor);
        Map<Integer, String> drawn;
        if (!already.isEmpty()) {
            // The first accumulator recognised the drawing: this one joins it with the same runes.
            drawn = new TreeMap<>(already.get(0).runes);
        } else {
            int score = d.score(s.placed);
            if (score < Diagram.PASS_PERCENT) {
                if (age % 60 == 7) {
                    broadcast(level, pos, Component.literal(d.name + " not recognised yet: " + score + "% (needs "
                            + Diagram.PASS_PERCENT + "%). Use the Sand Bag to change the runes."));
                }
                return;
            }
            drawn = new TreeMap<>(s.placed);
        }

        Result r = Runes.INTERPRETER.interpret(d.temple, Diagram.placements(drawn));
        if (r.status() != Result.Status.COMPOSED || !r.behaviours().equals(List.of(d.behaviour))) {
            broadcast(level, pos, Component.literal(d.name + " is drawn, but its runes do not make its effect: " + r.summary()));
            return;
        }

        diagramId = d.id;
        spot = Layout.spotAt(d, s.anchor, pos);
        runes = drawn;
        armed = false;
        countdown = 0;
        fxTicks = 0;
        setChanged();
        if (already.isEmpty()) {
            broadcast(level, pos, Component.literal(d.name + " recognised. It needs " + d.manaCost + " mana from "
                    + d.accumulators.size() + " accumulator(s)."));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5f, 0.8f);
            Fx.shockwave(level, Layout.centre(d, s.anchor), 0x66F0FF, 4, 3);
        } else {
            broadcast(level, pos, Component.literal(d.name + " accumulator placed (" + (already.size() + 1) + " / "
                    + d.accumulators.size() + ")."));
        }
    }

    // ------------------------------------------------------------------ TRAP

    private void tickTrap(ServerLevel level, BlockPos pos, Diagram d, BlockPos anchor, List<ManaAccumulatorBlockEntity> group) {
        if (!armed) {
            if (spend(level, group, d.manaCost)) {
                armed = true;
                setChanged();
                setSelfCloaked(level, pos, true);
                level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0f, 0.6f);
                broadcast(level, pos, Component.literal("Trap armed. It is hidden."));
            } else if (age % 60 == 0) {
                broadcast(level, pos, Component.literal(d.name + " needs " + d.manaCost + " mana (" + manaIn(group)
                        + " stored). Use the Charged Mana Accumulator from the creative tab, or /mtm mana fill."));
            }
            return;
        }
        if (age % 4 != 0) return;
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, Layout.footprint(d, anchor),
                le -> le.isAlive() && !le.isSpectator() && !(le instanceof ArmorStand)
                        && !(owner != null && le.getUUID().equals(owner)));
        if (!victims.isEmpty()) detonate(level, d, anchor);
    }

    private void detonate(ServerLevel level, Diagram d, BlockPos anchor) {
        Vec3 c = Layout.centre(d, anchor);
        unbindAll(level, d, anchor);
        level.explode(null, c.x, c.y + 0.3, c.z, 3.2f, Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.5, c.z, 60, 1.2, 0.6, 1.2, 0.08);
    }

    // ------------------------------------------------------------------ DISGUISE

    private void tickDisguise(ServerLevel level, BlockPos pos, Diagram d, BlockPos anchor, List<ManaAccumulatorBlockEntity> group) {
        Vec3 c = Layout.centre(d, anchor);
        if (fxTicks > 0) {
            fxTicks--;
            spiral(level, c, fxColor, fxTicks, d.size.width * 0.35);
        }
        if (age % 10 != 3) return;

        AABB box = Layout.footprint(d, anchor);
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, box,
                ie -> DISGUISE_ITEMS.containsKey(ie.getItem().getItem()));
        if (items.isEmpty()) return;
        List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, box);
        if (players.isEmpty()) return;

        if (manaIn(group) < d.manaCost) {
            if (age % 60 == 3) {
                broadcast(level, pos, Component.literal(d.name + " needs " + d.manaCost + " mana (" + manaIn(group) + " stored)."));
            }
            return;
        }

        ItemEntity ie = items.get(0);
        int code = DISGUISE_ITEMS.get(ie.getItem().getItem());
        consumeOne(ie);
        spend(level, group, d.manaCost);

        fxColor = code >= 0 ? Rank.byIndex(code).rgb : 0x555566;
        fxTicks = SPIRAL_TICKS;
        level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.2f, 1.3f);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2f, 1.5f);

        for (ServerPlayer p : players) {
            RankLogic.applyDisguise(p, code, DISGUISE_TICKS);
            Component what = code >= 0 ? Component.literal("Your aura now shows ").append(Rank.byIndex(code).colored())
                    : Component.literal("Your aura is hidden.");
            p.displayClientMessage(what, true);
        }
    }

    private static void spiral(ServerLevel level, Vec3 c, int rgb, int remaining, double radius) {
        DustParticleOptions dust = Fx.dust(rgb, 1.2f);
        double a = remaining * 0.45;
        double y = c.y + (SPIRAL_TICKS - remaining) * 0.04;
        for (int k = 0; k < 4; k++) {
            double aa = a + k * (Math.PI / 2.0);
            level.sendParticles(dust, c.x + Math.cos(aa) * radius, y, c.z + Math.sin(aa) * radius, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ ANOMALY

    private void tickAnomaly(ServerLevel level, BlockPos pos, Diagram d, BlockPos anchor, List<ManaAccumulatorBlockEntity> group) {
        Vec3 c = Layout.centre(d, anchor);
        double half = d.size.width * 0.5;

        if (countdown > 0) {
            countdown--;
            double progress = 1.0 - countdown / (double) ANOMALY_COUNTDOWN;
            DustParticleOptions dark = Fx.dust(0x7A2CFF, 1.4f);
            int n = 3 + (int) (progress * 10);
            for (int i = 0; i < n; i++) {
                double ang = level.random.nextDouble() * Math.PI * 2.0;
                double rad = half * level.random.nextDouble();
                level.sendParticles(dark, c.x + Math.cos(ang) * rad, c.y + 0.1 + level.random.nextDouble() * 2.5 * progress,
                        c.z + Math.sin(ang) * rad, 1, 0, 0.05, 0, 0.02);
            }
            if (countdown % 20 == 0) {
                level.playSound(null, BlockPos.containing(c), SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT,
                        2.0f, 0.5f + (float) progress);
            }
            if (countdown == 60 || countdown == 30) {
                double ang = level.random.nextDouble() * Math.PI * 2.0;
                Fx.lightning(level, new Vec3(c.x + Math.cos(ang) * half, c.y, c.z + Math.sin(ang) * half));
            }
            if (countdown == 0) fireAnomaly(level, d, anchor);
            return;
        }

        if (age % 10 != 3) return;
        AABB box = Layout.footprint(d, anchor);
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, box,
                ie -> SPECIES_ITEMS.containsKey(ie.getItem().getItem()));
        if (items.isEmpty()) return;

        if (manaIn(group) < d.manaCost) {
            if (age % 60 == 3) {
                broadcast(level, pos, Component.literal(d.name + " needs " + d.manaCost + " mana (" + manaIn(group) + " stored)."));
            }
            return;
        }

        ItemEntity ie = items.get(0);
        EntityType<?> type = SPECIES_ITEMS.get(ie.getItem().getItem());
        species = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        consumeOne(ie);
        spend(level, group, d.manaCost);
        countdown = ANOMALY_COUNTDOWN;
        setChanged();
        broadcast(level, pos, Component.literal("The air tears open..."));
        level.playSound(null, BlockPos.containing(c), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 1.0f, 0.5f);
    }

    private void fireAnomaly(ServerLevel level, Diagram d, BlockPos anchor) {
        Vec3 c = Layout.centre(d, anchor);
        double half = d.size.width * 0.5;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(new ResourceLocation(species)).orElse(EntityType.ZOMBIE);

        Fx.lightning(level, c);
        for (int i = 0; i < 4; i++) {
            double ang = i * Math.PI / 2.0 + 0.4;
            Fx.lightning(level, new Vec3(c.x + Math.cos(ang) * half * 0.8, c.y, c.z + Math.sin(ang) * half * 0.8));
        }
        Fx.shockwave(level, c, 0x9B4DFF, 12, 2);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1.0, c.z, 120, 1.0, 1.0, 1.0, 0.3);
        level.playSound(null, BlockPos.containing(c), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0f, 0.7f);

        RankLogic.spawnRanked(level, type, new Vec3(c.x, c.y + 0.2, c.z), Rank.DIAMOND);

        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(c) < 48.0 * 48.0) {
                Fx.title(p, Fx.colored("ANOMALY", 0xFF3030), Component.literal("Something crossed over"), 5, 40, 20);
            }
        }

        unbindAll(level, d, anchor);
    }

    // ------------------------------------------------------------------ LAUNCH and HEALING

    /** Pays the mana cost once. Returns true once the circle is armed. */
    private boolean arm(ServerLevel level, BlockPos pos, Diagram d, List<ManaAccumulatorBlockEntity> group, String readyMessage) {
        if (armed) return true;
        if (spend(level, group, d.manaCost)) {
            armed = true;
            setChanged();
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.4f);
            broadcast(level, pos, Component.literal(readyMessage));
            return true;
        }
        if (age % 60 == 0) {
            broadcast(level, pos, Component.literal(d.name + " needs " + d.manaCost + " mana (" + manaIn(group) + " stored)."));
        }
        return false;
    }

    /** Every second, everything standing in the circle is thrown up. */
    private void tickLaunch(ServerLevel level, BlockPos pos, Diagram d, BlockPos anchor) {
        if (age % 20 != 0) return;
        List<LivingEntity> people = level.getEntitiesOfClass(LivingEntity.class, Layout.footprint(d, anchor),
                le -> le.isAlive() && !le.isSpectator() && !(le instanceof ArmorStand));
        if (people.isEmpty()) return;
        Vec3 c = Layout.centre(d, anchor);
        for (LivingEntity le : people) {
            le.setDeltaMovement(le.getDeltaMovement().x, 1.1, le.getDeltaMovement().z);
            le.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.2, c.z, 30, d.size.width * 0.4, 0.1, d.size.width * 0.4, 0.05);
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.0f, 1.6f);
    }

    /** Every two seconds, players standing in the ring get regeneration. Monsters are not healed. */
    private void tickHealing(ServerLevel level, BlockPos pos, Diagram d, BlockPos anchor) {
        if (age % 40 != 0) return;
        List<ServerPlayer> people = level.getEntitiesOfClass(ServerPlayer.class, Layout.footprint(d, anchor), sp -> sp.isAlive());
        if (people.isEmpty()) return;
        Vec3 c = Layout.centre(d, anchor);
        for (ServerPlayer sp : people) {
            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1));
        }
        level.sendParticles(ParticleTypes.HEART, c.x, c.y + 1.0, c.z, 6, d.size.width * 0.35, 0.3, d.size.width * 0.35, 0.02);
    }

    // ------------------------------------------------------------------ the group of accumulators

    /** The accumulators bound to this temple that are present, in spot order. */
    private static List<ManaAccumulatorBlockEntity> boundMembers(ServerLevel level, Diagram d, BlockPos anchor) {
        List<ManaAccumulatorBlockEntity> out = new ArrayList<>();
        for (int a : d.accumulators) {
            if (level.getBlockEntity(Layout.blockOf(d, anchor, a)) instanceof ManaAccumulatorBlockEntity be
                    && be.isBound(d.id, a)) {
                out.add(be);
            }
        }
        return out;
    }

    private static void unbindAll(ServerLevel level, Diagram d, BlockPos anchor) {
        for (ManaAccumulatorBlockEntity be : boundMembers(level, d, anchor)) {
            be.clearBinding(level);
        }
    }

    private static int manaIn(List<ManaAccumulatorBlockEntity> group) {
        int sum = 0;
        for (ManaAccumulatorBlockEntity be : group) sum += be.mana;
        return sum;
    }

    /** Takes {@code cost} mana from the group, if the group has that much together. */
    private static boolean spend(ServerLevel level, List<ManaAccumulatorBlockEntity> group, int cost) {
        if (manaIn(group) < cost) return false;
        int left = cost;
        for (ManaAccumulatorBlockEntity be : group) {
            int take = Math.min(be.mana, left);
            be.mana -= take;
            left -= take;
            be.setChanged();
            be.refreshCharge(level, be.getBlockPos());
            if (left == 0) break;
        }
        return true;
    }

    /** Forgets the bound drawing: used when a circle has fired, detonated or is broken. */
    void clearBinding(ServerLevel level) {
        diagramId = "";
        spot = -1;
        runes = new TreeMap<>();
        armed = false;
        countdown = 0;
        fxTicks = 0;
        species = "";
        setChanged();
        setSelfCloaked(level, getBlockPos(), false);
    }

    private static void consumeOne(ItemEntity ie) {
        ItemStack st = ie.getItem().copy();
        st.shrink(1);
        if (st.isEmpty()) ie.discard();
        else ie.setItem(st);
    }

    private void setSelfCloaked(ServerLevel level, BlockPos pos, boolean cloaked) {
        BlockState cur = level.getBlockState(pos);
        if (cur.is(ModRegistry.MANA_ACCUMULATOR.get()) && cur.getValue(ManaAccumulatorBlock.CLOAKED) != cloaked) {
            level.setBlock(pos, cur.setValue(ManaAccumulatorBlock.CLOAKED, cloaked), 3);
        }
    }

    private void refreshCharge(ServerLevel level, BlockPos pos) {
        BlockState cur = level.getBlockState(pos);
        if (!cur.is(ModRegistry.MANA_ACCUMULATOR.get())) return;
        int c = mana >= CAPACITY * 0.9 ? 3 : mana >= CAPACITY * 0.5 ? 2 : mana >= CAPACITY * 0.15 ? 1 : 0;
        if (cur.getValue(ManaAccumulatorBlock.CHARGE) != c) {
            level.setBlock(pos, cur.setValue(ManaAccumulatorBlock.CHARGE, c), 3);
        }
    }

    private static void broadcast(ServerLevel level, BlockPos pos, Component msg) {
        Vec3 c = Vec3.atCenterOf(pos);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(c) < 24.0 * 24.0) p.displayClientMessage(msg, true);
        }
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Mana", mana);
        tag.putString("Diagram", diagramId);
        tag.putInt("Spot", spot);
        tag.putString("Runes", Diagram.encode(runes));
        tag.putBoolean("Armed", armed);
        tag.putInt("Countdown", countdown);
        tag.putString("Species", species);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        mana = Math.max(0, Math.min(CAPACITY, tag.getInt("Mana")));
        diagramId = tag.getString("Diagram");
        spot = tag.contains("Spot") ? tag.getInt("Spot") : -1;
        runes = new TreeMap<>(Diagram.decode(tag.getString("Runes")));
        armed = tag.getBoolean("Armed");
        countdown = tag.getInt("Countdown");
        species = tag.getString("Species");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }
}
