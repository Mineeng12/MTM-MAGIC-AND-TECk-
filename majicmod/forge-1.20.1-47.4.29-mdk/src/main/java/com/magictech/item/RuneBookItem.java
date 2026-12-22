package com.magictech.item;

import com.magictech.ModRegistry;
import com.magictech.rune.Diagram;
import com.magictech.rune.DiagramManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Rune Book. Holds up to five diagram scrolls.
 *  Hold a scroll in your other hand and right-click the book (in the air): files the scroll in the book.
 *  Right-click the book in the air with an empty other hand: takes out the selected scroll.
 *  Sneak + right-click (air or ground): select the next scroll.
 *  Right-click the ground: projects the selected scroll's diagram as a particle hologram.
 */
public class RuneBookItem extends Item {
    public static final int SLOTS = 5;
    private static final String SCROLLS = "Scrolls";
    private static final String SELECTED = "Selected";

    public RuneBookItem(Properties properties) {
        super(properties);
    }

    /** The scrolls in the book, in order. */
    public static List<ItemStack> scrolls(ItemStack book) {
        List<ItemStack> out = new ArrayList<>();
        if (!book.hasTag()) return out;
        ListTag list = book.getTag().getList(SCROLLS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < SLOTS; i++) {
            ItemStack s = ItemStack.of(list.getCompound(i));
            if (s.getItem() instanceof ScrollItem) out.add(s);
        }
        return out;
    }

    /** The diagram of the selected scroll, or null if the book is empty. */
    @Nullable
    public static Diagram selected(ItemStack book) {
        List<ItemStack> list = scrolls(book);
        if (list.isEmpty()) return null;
        return ((ScrollItem) list.get(selectedIndex(book, list.size())).getItem()).diagram;
    }

    /** A book with all five scrolls in it. The kit uses this. */
    public static ItemStack full() {
        ItemStack book = new ItemStack(ModRegistry.RUNE_BOOK.get());
        List<ItemStack> list = new ArrayList<>();
        for (RegistryObject<Item> s : ModRegistry.SCROLLS.values()) list.add(new ItemStack(s.get()));
        save(book, list);
        return book;
    }

    private static void save(ItemStack book, List<ItemStack> list) {
        ListTag tag = new ListTag();
        for (ItemStack s : list) tag.add(s.save(new CompoundTag()));
        book.getOrCreateTag().put(SCROLLS, tag);
    }

    private static int selectedIndex(ItemStack book, int size) {
        if (size == 0) return 0;
        int i = book.hasTag() ? book.getTag().getInt(SELECTED) : 0;
        return Math.max(0, Math.min(i, size - 1));
    }

    private static String nameOf(ItemStack scroll) {
        return ((ScrollItem) scroll.getItem()).diagram.name;
    }

    private static void cycle(ItemStack book, Player player) {
        List<ItemStack> list = scrolls(book);
        if (list.isEmpty()) {
            player.displayClientMessage(Component.literal("The Rune Book is empty. Hold a scroll in your other hand and right-click the book."), true);
            return;
        }
        int next = (selectedIndex(book, list.size()) + 1) % list.size();
        book.getOrCreateTag().putInt(SELECTED, next);
        player.displayClientMessage(Component.literal("Rune Book: " + (next + 1) + " / " + list.size() + "  " + nameOf(list.get(next))), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(book);

        if (player.isShiftKeyDown()) {
            cycle(book, player);
            return InteractionResultHolder.success(book);
        }

        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack hand2 = player.getItemInHand(other);
        List<ItemStack> list = scrolls(book);

        if (hand2.getItem() instanceof ScrollItem) {
            if (list.size() >= SLOTS) {
                player.displayClientMessage(Component.literal("The Rune Book is full (5 / 5). Take a scroll out first."), true);
            } else {
                ItemStack filed = hand2.copy();
                filed.setCount(1);
                list.add(filed);
                save(book, list);
                player.setItemInHand(other, ItemStack.EMPTY);
                player.displayClientMessage(Component.literal("Filed " + nameOf(filed) + " (" + list.size() + " / 5)"), true);
            }
        } else if (hand2.isEmpty() && !list.isEmpty()) {
            int idx = selectedIndex(book, list.size());
            ItemStack taken = list.remove(idx);
            save(book, list);
            player.setItemInHand(other, taken);
            player.displayClientMessage(Component.literal("Took out " + nameOf(taken) + " (" + list.size() + " / 5 left)"), true);
        } else {
            Diagram d = selected(book);
            player.displayClientMessage(Component.literal(d == null
                    ? "Rune Book is empty. Hold a scroll in your other hand and right-click the book."
                    : "Rune Book: " + d.name + ". Right-click the ground to project it, sneak + right-click to switch."), true);
        }
        return InteractionResultHolder.success(book);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        ItemStack book = ctx.getItemInHand();

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) cycle(book, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (ctx.getClickedFace() != Direction.UP) {
            if (!level.isClientSide) player.displayClientMessage(Component.literal("Aim at the top of a block on flat ground."), true);
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            Diagram d = selected(book);
            if (d == null) {
                player.displayClientMessage(Component.literal("The Rune Book is empty. Hold a scroll in your other hand and right-click the book."), true);
            } else {
                BlockPos anchor = ctx.getClickedPos().above();
                DiagramManager.project(sp, d, anchor);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        List<ItemStack> list = scrolls(stack);
        if (list.isEmpty()) {
            tooltip.add(Component.literal("Empty. Hold a scroll in your other hand and right-click this book."));
        } else {
            int sel = selectedIndex(stack, list.size());
            for (int i = 0; i < list.size(); i++) {
                tooltip.add(Component.literal((i == sel ? "> " : "  ") + (i + 1) + ". " + nameOf(list.get(i))));
            }
        }
        tooltip.add(Component.literal("Right-click ground: project the selected diagram"));
        tooltip.add(Component.literal("Sneak + right-click: next scroll"));
    }
}
