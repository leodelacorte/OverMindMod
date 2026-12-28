package com.modtek.machines;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.modtek.core.ShapeUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Base das maquinas 1x1 da Era 1: frente virada para o jogador, estado RUNNING, forma (desenhada com a frente
 * para o norte) girada para cada direcao, e ticker de animacao no cliente ({@link MachineBlockEntity}).
 * Provisorio ate a Fase 2: clique com o botao direito liga/desliga para ver a animacao.
 */
public abstract class MachineBlock extends HorizontalDirectionalBlock implements EntityBlock {

    /** Rodando ilumina em volta (luz de trabalho); parada, so o que o registro der. */
    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        int base = super.getLightEmission(state, level, pos);
        return state.getValue(RUNNING) ? Math.max(base, 9) : base;
    }
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");

    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    protected MachineBlock(Properties properties, VoxelShape shapeNorth) {
        super(properties);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            shapes.put(d, ShapeUtil.rotateFromNorth(shapeNorth, d));
        }
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m) {  // maquinas de verdade: painel
            if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                net.minecraftforge.network.NetworkHooks.openScreen(sp, m, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            boolean on = !state.getValue(RUNNING);
            level.setBlock(pos, state.setValue(RUNNING, on), Block.UPDATE_ALL);
            com.modtek.core.ModSounds.play(level, pos, "machine.gears", 0.45f, on ? 1.25f : 0.85f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Converte (x, z) do modelo (frente para o norte, 0..1) para o mundo conforme a rotacao do blockstate. */
    public static double[] toWorld(Direction facing, double x, double z) {
        return switch (facing) {
            case EAST -> new double[]{1 - z, x};
            case SOUTH -> new double[]{1 - x, 1 - z};
            case WEST -> new double[]{z, 1 - x};
            default -> new double[]{x, z};
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide) {
            return (lvl, p, st, be) -> {
                if (be instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m) m.serverTick(lvl);
            };
        }
        return (lvl, p, st, be) -> {
            if (be instanceof MachineBlockEntity machine) {
                machine.clientTick(st);
            }
        };
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m) {
            m.dropContents(level);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof com.modtek.machines.shaping.ShapingMachineBlockEntity m ? m.signal() : 0;
    }
}
