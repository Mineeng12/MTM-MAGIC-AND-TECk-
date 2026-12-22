package com.magictech.tech;

import com.magictech.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The screen logic shared by every tech machine. Layout (the client draws the same numbers):
 *   inputs at y=35: one input at x=62; two inputs at x=44 and x=62
 *   output at x=116, y=35 (processors only)
 *   player inventory at y=84, hotbar at y=142
 *
 * ContainerData: 0 energy, 1 capacity (unused, the kind knows it), 2 progress, 3 craft time,
 *                4 fuel left, 5 fuel total, 6 working (0 or 1).
 */
public class MachineMenu extends AbstractContainerMenu {
    public static final int DATA_SIZE = 7;
    /** Container slot of the output in MachineBlockEntity. */
    public static final int OUTPUT_INDEX = 2;

    private final MachineKind kind;
    private final Container container;
    private final ContainerData data;
    /** Number of machine slots (inputs and output). The player's inventory comes after them. */
    public final int machineSlots;

    public MachineMenu(int id, Inventory inv, MachineKind kind, Level level, Container container, ContainerData data) {
        super(ModRegistry.MACHINE_MENU.get(), id);
        this.kind = kind;
        this.container = container;
        this.data = data;

        int inputs = kind.inputSlots();
        for (int i = 0; i < inputs; i++) {
            int x = inputs == 1 ? 62 : (i == 0 ? 44 : 62);
            addSlot(new MachineSlot(container, i, x, 35, level, kind, true));
        }
        if (kind.hasOutput()) {
            addSlot(new MachineSlot(container, OUTPUT_INDEX, 116, 35, level, kind, false));
        }
        machineSlots = slots.size();

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
        addDataSlots(data);
    }

    /** Client side: the block entity's slots are not synced, so the menu gets its own container and data. */
    public static MachineMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Level level = inv.player.level();
        BlockState st = level.getBlockState(pos);
        MachineKind kind = st.getBlock() instanceof MachineBlock mb ? mb.kind : MachineKind.ENERGY_CUBE;
        return new MachineMenu(id, inv, kind, level, new SimpleContainer(3), new SimpleContainerData(DATA_SIZE));
    }

    public MachineKind kind() {
        return kind;
    }

    public int energy() {
        return data.get(0);
    }

    public boolean working() {
        return data.get(6) != 0;
    }

    /** 0..1: craft progress for processors, fuel left for generators, 0 otherwise. */
    public float progressFraction() {
        if (kind.role == MachineKind.Role.PROCESSOR) {
            int t = data.get(3);
            return t > 0 ? Math.min(1f, data.get(2) / (float) t) : 0f;
        }
        if (kind.role == MachineKind.Role.GENERATOR) {
            int total = data.get(5);
            return total > 0 ? Math.min(1f, data.get(4) / (float) total) : 0f;
        }
        return 0f;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < machineSlots) {
            // machine -> player inventory
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // player inventory -> machine inputs (only the stacks an input takes)
            if (!moveItemStackTo(stack, 0, kind.inputSlots(), false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    /** An input takes what Recipes says it takes. The output never takes anything from the player. */
    private static final class MachineSlot extends Slot {
        private final int containerIndex;
        private final Level level;
        private final MachineKind kind;
        private final boolean input;

        MachineSlot(Container container, int containerIndex, int x, int y, Level level, MachineKind kind, boolean input) {
            super(container, containerIndex, x, y);
            this.containerIndex = containerIndex;
            this.level = level;
            this.kind = kind;
            this.input = input;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return input && Recipes.acceptsInput(level, kind, containerIndex, stack);
        }
    }
}
