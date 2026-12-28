package com.modtek.datacenter;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloco de rede 1x1 com FACING + ACTIVE e BE so de servidor (Unidade de Resfriamento, Roteador, Antena). */
public class DcMachineBlock extends HorizontalDirectionalBlock implements EntityBlock, DataLinkBlock {

    /** Pixels de dados subindo enquanto o roteador trabalha (so cliente; a opcao "particulas" reduz). */
    @Override
    public void animateTick(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource r) {
        if (!(state.getValue(ACTIVE) && net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath().equals("network_router")) || r.nextInt(4) != 0) return;
        level.addParticle(com.modtek.core.ModParticles.DATA_PIXEL.get(), pos.getX() + .2 + r.nextDouble() * .6, pos.getY() + .7,
                pos.getZ() + .2 + r.nextDouble() * .6, 0, .02, 0);
    }
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final Supplier<? extends BlockEntityType<? extends PoweredNodeBlockEntity>> type;
    private final BiFunction<BlockPos, BlockState, ? extends PoweredNodeBlockEntity> factory;
    private final VoxelShape shape;

    public DcMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PoweredNodeBlockEntity>> type,
                          BiFunction<BlockPos, BlockState, ? extends PoweredNodeBlockEntity> factory, VoxelShape shape) {
        super(properties);
        this.type = type;
        this.factory = factory;
        this.shape = shape;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        if (level.isClientSide || t != type.get()) return null;
        return (lvl, p, st, be) -> ((PoweredNodeBlockEntity) be).serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
