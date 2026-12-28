package com.modtek.surgery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/** Suporte do Prototipo: um braco na oficina que ganha tronco, cabeca e pernas, ate descer dali andando. */
public class BodyPrototypeBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    static {
        VoxelShape base = Block.box(1, 0, 1, 15, 3, 15);
        SHAPES.put(Direction.NORTH, Shapes.or(base, Block.box(6, 3, 11.5, 10, 30, 14.5)));
        SHAPES.put(Direction.SOUTH, Shapes.or(base, Block.box(6, 3, 1.5, 10, 30, 4.5)));
        SHAPES.put(Direction.WEST, Shapes.or(base, Block.box(11.5, 3, 6, 14.5, 30, 10)));
        SHAPES.put(Direction.EAST, Shapes.or(base, Block.box(1.5, 3, 6, 4.5, 30, 10)));
    }

    public BodyPrototypeBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return SHAPES.get(s.getValue(FACING)); }

    /** O corpo passa de um bloco de altura. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return ctx.getLevel().getBlockState(ctx.getClickedPos().above()).canBeReplaced(ctx) ? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof BodyPrototypeBlockEntity be) be.use(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && level.getBlockEntity(pos) instanceof BodyPrototypeBlockEntity be) be.dropParts();
        super.onRemove(s, level, pos, now, moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new BodyPrototypeBlockEntity(pos, s); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide ? null : (l, q, st, be) -> {
            if (be instanceof BodyPrototypeBlockEntity x) x.serverTick();
        };
    }
}
