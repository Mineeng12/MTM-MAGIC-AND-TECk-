package com.magictech.item;

import com.magictech.rune.DiagramManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sand Bag. Hold a rune in your other hand and right-click the top of a block on a rune spot of the projected temple:
 * the rune is placed there. Right-click a placed rune with an empty other hand to take it off.
 * Sneak + right-click also shows the score. Only works while a scroll is projected (see DiagramManager).
 */
public class SandBagItem extends Item {
    public SandBagItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer sp)) return InteractionResult.PASS;

        BlockPos target = ctx.getClickedPos().above();
        BlockState there = level.getBlockState(target);
        boolean free = (there.isAir() || there.canBeReplaced()) && there.getFluidState().isEmpty();
        if (!free) return InteractionResult.FAIL;

        InteractionHand hand = ctx.getHand();
        ItemStack other = sp.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        String rune = other.getItem() instanceof RuneItem ri ? ri.runeId : null;

        DiagramManager.Result r = DiagramManager.use(sp, target, rune);
        if (sp.isShiftKeyDown()) {
            Component score = DiagramManager.scoreText(sp);
            if (score != null) sp.displayClientMessage(score, true);
        }
        if (r == DiagramManager.Result.PLACED || r == DiagramManager.Result.REPLACED || r == DiagramManager.Result.REMOVED) {
            ctx.getItemInHand().hurtAndBreak(1, sp, pl -> pl.broadcastBreakEvent(hand));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }
}
