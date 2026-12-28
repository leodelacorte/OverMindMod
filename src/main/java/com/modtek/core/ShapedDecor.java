package com.modtek.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocos de decoracao com formato proprio: mesa, duto (gira nos 3 eixos) e pecas com frente. */
public final class ShapedDecor {
    private ShapedDecor() {}

    public static class Table extends Block {
        private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 13, 0, 16, 16, 16), Block.box(1, 0, 1, 3, 13, 3),
                Block.box(13, 0, 1, 15, 13, 3), Block.box(1, 0, 13, 3, 13, 15), Block.box(13, 0, 13, 15, 13, 15));

        public Table(Properties p) { super(p); }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    }

    public static class Duct extends RotatedPillarBlock {
        private static final VoxelShape X = Block.box(0, 4, 4, 16, 12, 12), Y = Block.box(4, 0, 4, 12, 16, 12), Z = Block.box(4, 4, 0, 12, 12, 16);

        public Duct(Properties p) { super(p); }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) {
            return switch (s.getValue(AXIS)) {
                case X -> X;
                case Y -> Y;
                case Z -> Z;
            };
        }
    }

    public static class Front extends HorizontalDirectionalBlock {
        public Front(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }
    }
}
