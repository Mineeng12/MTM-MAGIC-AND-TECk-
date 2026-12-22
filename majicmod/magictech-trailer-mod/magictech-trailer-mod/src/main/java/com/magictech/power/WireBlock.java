package com.magictech.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A power wire. Each side is connected when the neighbour there is another wire or a power block.
 * Connected sides are drawn as arms (see the multipart blockstate).
 */
public class WireBlock extends Block {
    public static final Map<Direction, BooleanProperty> PROPS = new EnumMap<>(Direction.class);
    private static final VoxelShape CENTER = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);

    static {
        PROPS.put(Direction.NORTH, BlockStateProperties.NORTH);
        PROPS.put(Direction.SOUTH, BlockStateProperties.SOUTH);
        PROPS.put(Direction.WEST, BlockStateProperties.WEST);
        PROPS.put(Direction.EAST, BlockStateProperties.EAST);
        PROPS.put(Direction.UP, BlockStateProperties.UP);
        PROPS.put(Direction.DOWN, BlockStateProperties.DOWN);

        ARMS.put(Direction.NORTH, Block.box(6, 6, 0, 10, 10, 6));
        ARMS.put(Direction.SOUTH, Block.box(6, 6, 10, 10, 10, 16));
        ARMS.put(Direction.WEST, Block.box(0, 6, 6, 6, 10, 10));
        ARMS.put(Direction.EAST, Block.box(10, 6, 6, 16, 10, 10));
        ARMS.put(Direction.UP, Block.box(6, 10, 6, 10, 16, 10));
        ARMS.put(Direction.DOWN, Block.box(6, 0, 6, 10, 6, 10));
    }

    public final WireTier tier;

    public WireBlock(WireTier tier) {
        super(BlockBehaviour.Properties.of()
                .strength(0.4f)
                .sound(SoundType.METAL)
                .noOcclusion()
                .noCollission());
        this.tier = tier;
        registerDefaultState(stateDefinition.any());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (BooleanProperty p : PROPS.values()) builder.add(p);
    }

    /** A side connects to a neighbouring wire or to anything that holds power. */
    public static boolean connects(BlockGetter level, BlockPos pos, Direction dir) {
        BlockPos n = pos.relative(dir);
        if (level.getBlockState(n).getBlock() instanceof WireBlock) return true;
        return level.getBlockEntity(n) instanceof PowerBlockEntity;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) {
            s = s.setValue(PROPS.get(d), connects(ctx.getLevel(), ctx.getClickedPos(), d));
        }
        return s;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PROPS.get(dir), connects(level, pos, dir));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape shape = CENTER;
        for (Direction d : Direction.values()) {
            if (state.getValue(PROPS.get(d))) shape = Shapes.or(shape, ARMS.get(d));
        }
        return shape;
    }
}
