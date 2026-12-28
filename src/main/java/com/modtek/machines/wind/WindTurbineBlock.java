package com.modtek.machines.wind;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.machines.TallPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Turbina Eolica Vertical (Darrieus), multibloco vertical 1x3 (modelos de tools/turbina/gerar_turbina.py).
 * Mecanica em {@link WindTurbineBlockEntity} e docs/GERADORES_ENERGIA.md.
 * BOTTOM = base com painel (mestre), MIDDLE = gaiola e rotor, TOP = coroa, anemometro e farol.
 * Clique direito: na alavanca do painel (frente da base) puxa/solta o freio; em qualquer outro ponto abre a tela.
 */
public class WindTurbineBlock extends HorizontalDirectionalBlock implements EntityBlock, com.modtek.core.energy.EnergyProxyBlock {
    /** Partes de cima nao tem BlockEntity: o cabo de energia liga nelas e a energia vem do BOTTOM. */
    @Override
    public BlockPos energyHost(BlockState state, BlockPos pos) {
        return pos.below(state.getValue(PART).index());
    }

    public static final EnumProperty<TallPart> PART = EnumProperty.create("part", TallPart.class);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    // formas simetricas (servem para qualquer FACING); a lanterna externa fica fora da colisao
    private static final VoxelShape BOTTOM_SHAPE = Shapes.or(
            Block.box(0.5, 0, 0.5, 15.5, 15.5, 15.5),                                   // base
            Block.box(3.5, 15.5, 3.5, 12.5, 16, 12.5),                                  // mancal
            Block.box(1.5, 15.5, 1.5, 4, 16, 4), Block.box(12, 15.5, 1.5, 14.5, 16, 4),  // colunas da gaiola
            Block.box(1.5, 15.5, 12, 4, 16, 14.5), Block.box(12, 15.5, 12, 14.5, 16, 14.5)).optimize();
    private static final VoxelShape MIDDLE_SHAPE = Shapes.or(
            Block.box(1.5, 0, 1.5, 14.5, 6, 14.5),                                      // gaiola e mancal
            Block.box(1, 5.5, 1, 15, 16, 15)).optimize();                               // rotor
    private static final VoxelShape TOP_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 14, 15),                                             // rotor e bracos
            Block.box(4.5, 14, 4.5, 11.5, 16, 11.5)).optimize();                        // cubo, farol e anemometro

    public WindTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, TallPart.BOTTOM).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        for (int i = 1; i <= 2; i++) {
            BlockPos up = pos.above(i);
            if (up.getY() >= level.getMaxBuildHeight() || !level.getBlockState(up).canBeReplaced(ctx)) {
                return null; // precisa de 2 blocos livres acima
            }
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(pos.above(), state.setValue(PART, TallPart.MIDDLE), Block.UPDATE_ALL);
            level.setBlock(pos.above(2), state.setValue(PART, TallPart.TOP), Block.UPDATE_ALL);
        }
    }

    /** Cada bloco precisa do vizinho de baixo e/ou de cima da mesma turbina; senao vira ar (e o BOTTOM dropa). */
    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        TallPart part = state.getValue(PART);
        boolean needUp = part != TallPart.TOP, needDown = part != TallPart.BOTTOM;
        if ((dir == Direction.UP && needUp) || (dir == Direction.DOWN && needDown)) {
            int expected = part.index() + (dir == Direction.UP ? 1 : -1);
            boolean intact = neighbor.is(this) && neighbor.getValue(PART).index() == expected
                    && neighbor.getValue(FACING) == state.getValue(FACING);
            if (!intact) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // no criativo, quebrar o MIDDLE/TOP apaga o BOTTOM sem dropar (igual a porta vanilla)
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) != TallPart.BOTTOM) {
            BlockPos bottom = pos.below(state.getValue(PART).index());
            BlockState bs = level.getBlockState(bottom);
            if (bs.is(this) && bs.getValue(PART) == TallPart.BOTTOM) {
                level.setBlock(bottom, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, bottom, Block.getId(bs));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == TallPart.BOTTOM ? new WindTurbineBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.WIND_TURBINE.get()) {
            return null;
        }
        return level.isClientSide
                ? (BlockEntityTicker<T>) (BlockEntityTicker<WindTurbineBlockEntity>) (lvl, p, st, be) -> be.clientTick()
                : (BlockEntityTicker<T>) (BlockEntityTicker<WindTurbineBlockEntity>) (lvl, p, st, be) -> be.serverTick(lvl, st);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos bottom = pos.below(state.getValue(PART).index());
        if (!(level.getBlockEntity(bottom) instanceof WindTurbineBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (state.getValue(PART) == TallPart.BOTTOM && onLever(state, pos, hit)) {
                be.toggleBrake();
            } else if (player instanceof ServerPlayer sp) {
                NetworkHooks.openScreen(sp, be, bottom);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** O clique caiu na caixa da alavanca de freio (frente da base, em pixels do modelo virado ao norte)? */
    private static boolean onLever(BlockState state, BlockPos pos, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front) {
            return false;
        }
        Vec3 v = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        double a = switch (front) {                 // coordenada ao longo da frente, como no modelo virado ao norte
            case EAST -> v.z;
            case SOUTH -> 1 - v.x;
            case WEST -> 1 - v.z;
            default -> v.x;
        };
        double px = a * 16, py = v.y * 16;
        return px >= 4 && px <= 7.5 && py >= 6 && py <= 12.5;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && state.getValue(PART) == TallPart.BOTTOM
                && level.getBlockEntity(pos) instanceof WindTurbineBlockEntity be) {
            be.dropContents(level);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(PART)) {
            case BOTTOM -> BOTTOM_SHAPE;
            case MIDDLE -> MIDDLE_SHAPE;
            case TOP -> TOP_SHAPE;
        };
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
