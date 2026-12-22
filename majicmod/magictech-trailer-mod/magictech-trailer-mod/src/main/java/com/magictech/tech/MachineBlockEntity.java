package com.magictech.tech;

import com.magictech.essence.EssenceCarry;

import com.magictech.ModRegistry;
import com.magictech.power.PowerBlockEntity;
import com.magictech.power.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * The brain of every tech machine. What it does depends on its MachineKind:
 *  GENERATOR   burns fuel (Combustion Dynamo), reacts Essence Orbs (Essence Reactor), or takes sunlight (Solar Array)
 *              and pushes energy into the grid.
 *  STORAGE     holds a big buffer and both gives and takes energy (Energy Cube).
 *  PROCESSOR   crafts from up to two input slots into one output slot while it has energy.
 *  INCINERATOR burns the item in its slot, for energy.
 *
 * Right-click opens the machine's screen (MachineMenu / MachineScreen). The block entity is the container
 * behind the menu's slots, and it is the MenuProvider.
 *
 * All numbers are TRAILER PLACEHOLDERS.
 */
public class MachineBlockEntity extends BlockEntity implements PowerBlockEntity, Container, MenuProvider {
    private static final int ESSENCE_BURN_TICKS = 400;
    private static final int INCINERATE_COST = 10;
    private static final int INCINERATE_EVERY = 10;

    private final MachineKind kind;
    /** Slots 0 and 1 are inputs, slot 2 is the output (processors only). */
    private final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private int energy;
    /** Generators: ticks of fuel left, and the total that fuel gave. */
    private int burn;
    private int burnMax;
    /** Processors: ticks into the current craft. */
    private int progress;
    /** Incinerator: ticks of flame left. */
    private int flash;
    private boolean working;
    private int age;

    /** What the screen shows. On the server these are the live values; the client gets them synced. */
    public final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy;
                case 1 -> kind.capacity;
                case 2 -> progress;
                case 3 -> kind.time;
                case 4 -> burn;
                case 5 -> burnMax;
                case 6 -> working ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {
            // Server side only. The client never writes these.
        }

        @Override
        public int getCount() {
            return MachineMenu.DATA_SIZE;
        }
    };

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MACHINE_BE.get(), pos, state);
        this.kind = ((MachineBlock) state.getBlock()).kind;
    }

    // ------------------------------------------------------------------ power

    @Override
    public int energy() {
        return energy;
    }

    @Override
    public int capacity() {
        return kind.capacity;
    }

    @Override
    public boolean canSupply() {
        return kind.role == MachineKind.Role.GENERATOR || kind.role == MachineKind.Role.STORAGE;
    }

    @Override
    public boolean canAccept() {
        return kind.role != MachineKind.Role.GENERATOR;
    }

    @Override
    public int extract(int max) {
        int n = Math.max(0, Math.min(max, energy));
        if (n > 0) {
            energy -= n;
            setChanged();
        }
        return n;
    }

    @Override
    public int insert(int max) {
        int n = Math.max(0, Math.min(max, kind.capacity - energy));
        if (n > 0) {
            energy += n;
            setChanged();
        }
        return n;
    }

    // ------------------------------------------------------------------ container (the menu's slots)

    @Override
    public int getContainerSize() {
        return items.length;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < items.length ? items[slot] : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= items.length || items[slot].isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack out = items[slot].split(amount);
        setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= items.length) return ItemStack.EMPTY;
        ItemStack s = items[slot];
        items[slot] = ItemStack.EMPTY;
        return s;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= items.length) return;
        items[slot] = stack;
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        Arrays.fill(items, ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.magictech." + kind.id);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new MachineMenu(id, inv, kind, level, this, data);
    }

    // ------------------------------------------------------------------ ticking

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        age++;
        switch (kind.role) {
            case GENERATOR -> tickGenerator(level, pos);
            case PROCESSOR -> tickProcessor(level, pos);
            case STORAGE -> working = energy > 0;
            case INCINERATOR -> tickIncinerator(level, pos);
        }
        if (flash > 0) flash--;

        if (canSupply() && energy > 0 && age % PowerGrid.PASS_TICKS == 0) {
            PowerGrid.distribute(level, pos, this);
        }

        boolean active = working || flash > 0;
        BlockState st = level.getBlockState(pos);
        if (st.getValue(MachineBlock.ACTIVE) != active) {
            level.setBlock(pos, st.setValue(MachineBlock.ACTIVE, active), 3);
        }
    }

    private void tickGenerator(ServerLevel level, BlockPos pos) {
        if (burn <= 0 && energy < kind.capacity) {
            if (kind == MachineKind.COMBUSTION_DYNAMO) {
                int t = items[0].isEmpty() ? 0 : ForgeHooks.getBurnTime(items[0], null);
                if (t > 0) {
                    burn = t;
                    burnMax = t;
                    items[0].shrink(1);
                    setChanged();
                }
            } else if (kind == MachineKind.ESSENCE_REACTOR && EssenceCarry.isEssence(items[0])) {
                burn = ESSENCE_BURN_TICKS;
                burnMax = ESSENCE_BURN_TICKS;
                items[0].shrink(1);
                setChanged();
            }
        }

        int produce = 0;
        if (kind == MachineKind.SOLAR_ARRAY) {
            long t = level.getDayTime() % 24000L;
            if (t < 12000L && level.canSeeSky(getBlockPos().above())) produce = kind.output;
        } else if (burn > 0) {
            produce = kind.output;
            burn--;
        }

        working = produce > 0;
        if (produce > 0 && energy < kind.capacity) {
            energy = Math.min(kind.capacity, energy + produce);
            setChanged();
        }
    }

    private void tickProcessor(ServerLevel level, BlockPos pos) {
        Recipes.Recipe r = Recipes.find(level, kind, items[0], items[1]);
        boolean fits = r != null && (items[2].isEmpty()
                || (items[2].is(r.out()) && items[2].getCount() + r.outCount() <= items[2].getMaxStackSize()));
        if (!fits) {
            working = false;
            progress = 0;
            return;
        }
        if (energy < kind.rate) {
            working = false;
            return;
        }

        energy -= kind.rate;
        working = true;
        progress++;
        setChanged();
        if (progress < kind.time) return;

        progress = 0;
        items[0].shrink(r.aCount());
        if (r.b() != null) items[1].shrink(r.bCount());
        if (items[2].isEmpty()) items[2] = new ItemStack(r.out(), r.outCount());
        else items[2].grow(r.outCount());

        Vec3 c = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 0.6, c.z, 6, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.4f, 1.4f);
    }

    private void tickIncinerator(ServerLevel level, BlockPos pos) {
        if (age % INCINERATE_EVERY != 0 || items[0].isEmpty() || energy < INCINERATE_COST) return;
        energy -= INCINERATE_COST;
        items[0].shrink(1);
        flash = 10;
        setChanged();
        Vec3 c = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.5, c.z, 8, 0.3, 0.2, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.2f);
    }

    // ------------------------------------------------------------------ breaking and saving

    /** Called by MachineBlock when the block is broken: the items inside spill out. */
    public void dropContents(Level level, BlockPos pos) {
        for (ItemStack s : items) {
            if (!s.isEmpty()) Block.popResource(level, pos, s);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy);
        tag.putInt("Burn", burn);
        tag.putInt("BurnMax", burnMax);
        tag.putInt("Progress", progress);
        for (int i = 0; i < items.length; i++) {
            tag.put("Item" + i, items[i].save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy = Math.max(0, Math.min(kind.capacity, tag.getInt("Energy")));
        burn = tag.getInt("Burn");
        burnMax = tag.getInt("BurnMax");
        progress = tag.getInt("Progress");
        for (int i = 0; i < items.length; i++) {
            items[i] = ItemStack.of(tag.getCompound("Item" + i));
        }
    }
}
