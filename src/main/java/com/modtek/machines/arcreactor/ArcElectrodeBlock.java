package com.modtek.machines.arcreactor;

import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Eletrodo de Alta Tensao: flange de aco, anel de cobre, isolador ceramico, coluna e ponta de tungstenio.
 * TIP = para onde a ponta aponta (o terminal acerta ao formar: de baixo para cima, de cima para baixo).
 * LIT = arco aceso (a ponta ilumina a camara).
 */
public class ArcElectrodeBlock extends Block {
    public static final DirectionProperty TIP = BlockStateProperties.VERTICAL_DIRECTION;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape UP = Shapes.or(Block.box(1, 0, 1, 15, 4, 15), Block.box(5, 4, 5, 11, 12, 11));
    private static final VoxelShape DOWN = Shapes.or(Block.box(1, 12, 1, 15, 16, 15), Block.box(5, 4, 5, 11, 12, 11));
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(Direction.UP, UP, Direction.DOWN, DOWN);

    public ArcElectrodeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIP, Direction.UP).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIP, LIT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(TIP, ctx.getClickedFace() == Direction.DOWN ? Direction.DOWN : Direction.UP);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(TIP));
    }
}
