package com.modtek.machines.peltier;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ShapeUtil;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/**
 * Celula Termoeletrica (Peltier), bloco 1x1 (modelos de tools/peltier/gerar_peltier.py). Frente = entrada quente
 * (boca de latao), tras = radiador frio, lateral esquerda = painel e saida de FE. LIT acende quando gera.
 * Fisica em {@link PeltierGeneratorBlockEntity}; clique direito abre a tela de telemetria.
 */
public class PeltierGeneratorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        // frente para o norte, x local = 16 - bx
        VoxelShape north = Shapes.or(
                Block.box(1, 0, 1, 15, 1.5, 15),        // pes
                Block.box(0, 1.5, 0, 16, 14.5, 16),     // corpo, boca, painel, aletas e cantoneiras
                Block.box(2, 14.5, 2, 14.5, 16, 14),    // ponte, fitas e cotovelo
                Block.box(4.5, 16, 9.5, 11.5, 20.5, 12.5)); // capacitores
        for (Direction d : Direction.Plane.HORIZONTAL) {
            SHAPES.put(d, ShapeUtil.rotateFromNorth(north.optimize(), d));
        }
    }

    public PeltierGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PeltierGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.PELTIER_GENERATOR.get()) {
            return null;
        }
        return level.isClientSide
                ? (BlockEntityTicker<T>) (BlockEntityTicker<PeltierGeneratorBlockEntity>) (lvl, p, st, be) -> be.clientTick()
                : (BlockEntityTicker<T>) (BlockEntityTicker<PeltierGeneratorBlockEntity>) (lvl, p, st, be) -> be.serverTick(lvl, st);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PeltierGeneratorBlockEntity be) {
            NetworkHooks.openScreen(sp, be, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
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
