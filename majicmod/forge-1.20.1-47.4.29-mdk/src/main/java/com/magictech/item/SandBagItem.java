package com.magictech.item;

import com.magictech.rune.DiagramManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Right-click the top of a block to draw a point of the rune pattern there. No block is placed: the point becomes
 * a particle line joined to the one before it. Right-click a point you already placed to remove it.
 * Only works while a scroll is projected (see DiagramManager).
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

        DiagramManager.Result r = DiagramManager.addPoint(sp, target);
        if (r == DiagramManager.Result.ADDED) {
            ctx.getItemInHand().hurtAndBreak(1, sp, pl -> pl.broadcastBreakEvent(ctx.getHand()));
            return InteractionResult.SUCCESS;
        }
        return r == DiagramManager.Result.REMOVED ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
