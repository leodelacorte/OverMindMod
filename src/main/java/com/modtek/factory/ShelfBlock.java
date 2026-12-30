package com.modtek.factory;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.BlockPos;

/** Estantes vizinhas viram um movel so: somem os pes do meio e as prateleiras se emendam. */
public class ShelfBlock extends StorageBlock {
    public ShelfBlock(Properties p) {
        super(p, true);
        BlockState s = stateDefinition.any();
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), false);
        registerDefaultState(s);
    }

    private static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case WEST -> BlockStateProperties.WEST;
            default -> BlockStateProperties.EAST;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.NORTH, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST);
    }

    private BlockState joined(BlockState s, BlockGetter l, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), l.getBlockState(pos.relative(d)).is(this));
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return joined(defaultBlockState(), c.getLevel(), c.getClickedPos()); }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos pos, BlockPos at) {
        return d.getAxis().isHorizontal() ? s.setValue(side(d), other.is(this)) : s;
    }
}
