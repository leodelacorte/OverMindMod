package com.modtek.machines.furnace;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ShapeUtil;
import com.modtek.machines.PairPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/**
 * Forno de Inducao Eletromagnetica, multibloco 1x2 (modelos de tools/forno/gerar_forno.py).
 * LEFT: cadinho com bobinas (bloco mestre). RIGHT: gabinete com termometro e molde, em {@code facing.getCounterClockWise()}.
 * HEAT (0..3) escolhe o modelo incandescente: frio, ~500 C, ~950 C, ~1400 C+.
 */
public class InductionFurnaceBlock extends HorizontalDirectionalBlock implements EntityBlock {

    /** O metal incandescente ilumina: 0, 6, 10, 14 conforme o calor. */
    @Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return Math.max(super.getLightEmission(state, level, pos), new int[]{0, 6, 10, 14}[state.getValue(HEAT)]);
    }
    public static final EnumProperty<PairPart> PART = EnumProperty.create("part", PairPart.class);
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);

    private static final Map<Direction, VoxelShape> LEFT_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> RIGHT_SHAPES = new EnumMap<>(Direction.class);

    static {
        // frente para o norte, coordenadas locais de cada bloco (x = 16 - bx no LEFT, 32 - bx no RIGHT)
        VoxelShape left = Shapes.or(
                Block.box(0, 0, 0.5, 15.5, 7.5, 15.5),      // base trapezoidal + cantoneiras
                Block.box(1.5, 7, 2, 14.5, 16, 14),         // estrutura, bobinas e cadinho
                Block.box(0, 15.5, 7.5, 5, 17, 9.5));       // canaleta
        VoxelShape right = Shapes.or(
                Block.box(0.5, 0, 0.5, 16, 7.5, 15.5),      // base trapezoidal
                Block.box(1.5, 7, 1.5, 14.5, 15, 13.5),     // gabinete, termometro e cantoneiras
                Block.box(3, 15, 5, 11, 15.5, 11),          // molde de lingote
                Block.box(9, 15.5, 7.5, 16, 17, 9.5));      // canaleta
        for (Direction d : Direction.Plane.HORIZONTAL) {
            LEFT_SHAPES.put(d, ShapeUtil.rotateFromNorth(left.optimize(), d));
            RIGHT_SHAPES.put(d, ShapeUtil.rotateFromNorth(right.optimize(), d));
        }
    }

    public InductionFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, PairPart.LEFT).setValue(HEAT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, HEAT);
    }

    /** Direcao desta metade ate a outra. */
    public static Direction partnerDirection(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == PairPart.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    // ---------------------------------------------------------------------------------------------
    // Colocar / quebrar as duas metades juntas (igual a Bancada de Engenharia)
    // ---------------------------------------------------------------------------------------------
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos rightPos = ctx.getClickedPos().relative(facing.getCounterClockWise());
        Level level = ctx.getLevel();
        if (level.getWorldBorder().isWithinBounds(rightPos) && level.getBlockState(rightPos).canBeReplaced(ctx)) {
            return defaultBlockState().setValue(FACING, facing).setValue(PART, PairPart.LEFT);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(pos.relative(partnerDirection(state)), state.setValue(PART, PairPart.RIGHT), Block.UPDATE_ALL);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == partnerDirection(state)) {
            boolean intact = neighbor.is(this)
                    && neighbor.getValue(PART) != state.getValue(PART)
                    && neighbor.getValue(FACING) == state.getValue(FACING);
            if (!intact) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == PairPart.RIGHT) {
            BlockPos other = pos.relative(partnerDirection(state));
            BlockState otherState = level.getBlockState(other);
            if (otherState.is(this) && otherState.getValue(PART) == PairPart.LEFT) {
                // o conteudo do forno ainda cai (onRemove do LEFT); so o item do forno nao dropa
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, other, Block.getId(otherState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && state.getValue(PART) == PairPart.LEFT
                && level.getBlockEntity(pos) instanceof InductionFurnaceBlockEntity be) {
            be.dropContents(level);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    // ---------------------------------------------------------------------------------------------
    // Uso, block entity e efeitos
    // ---------------------------------------------------------------------------------------------
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof InductionFurnaceBlockEntity be) {
            InductionFurnaceBlockEntity master = be.master();
            if (master != null) {
                NetworkHooks.openScreen(sp, master, master.getBlockPos());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InductionFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.INDUCTION_FURNACE.get() || state.getValue(PART) != PairPart.LEFT) {
            return null;
        }
        return level.isClientSide
                ? (BlockEntityTicker<T>) (BlockEntityTicker<InductionFurnaceBlockEntity>) (lvl, p, st, be) -> be.clientTick()
                : (BlockEntityTicker<T>) (BlockEntityTicker<InductionFurnaceBlockEntity>) (lvl, p, st, be) -> be.serverTick(lvl);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int heat = state.getValue(HEAT);
        if (heat == 0 || state.getValue(PART) != PairPart.LEFT) {
            return;
        }
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5, top = pos.getY() + 14.2 / 16;
        if (random.nextInt(4 - heat) == 0) {               // fumaca termica leve
            level.addParticle(ParticleTypes.SMOKE, cx + (random.nextDouble() - 0.5) * 0.3, top + 0.1,
                    cz + (random.nextDouble() - 0.5) * 0.3, 0, 0.03, 0);
        }
        if (heat >= 2) {                                    // microfaiscas estaticas nas bobinas
            double ang = random.nextDouble() * Math.PI * 2;
            level.addParticle(com.modtek.core.ModParticles.BRASS_SPARK.get(), cx + Math.cos(ang) * 0.3, pos.getY() + (8 + random.nextInt(5)) / 16.0,
                    cz + Math.sin(ang) * 0.3, 0, 0, 0);
            level.addParticle(ParticleTypes.SMALL_FLAME, cx + (random.nextDouble() - 0.5) * 0.3, top,
                    cz + (random.nextDouble() - 0.5) * 0.3, 0, 0.02, 0);
        }
        if (heat == 3) {                                    // faiscas subindo do metal quase branco
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.LAVA, cx, top, cz, 0, 0, 0);
            }
            level.addParticle(ParticleTypes.WHITE_ASH, cx + (random.nextDouble() - 0.5) * 0.4, top + 0.2,
                    cz + (random.nextDouble() - 0.5) * 0.4, 0, 0.05, 0);
        }
        if (random.nextInt(12) == 0) {
            level.playLocalSound(cx, top, cz, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.5f, 1.2f, false);
        }
        if (random.nextInt(40) == 0) {                      // zumbido da inducao
            var hum = com.modtek.core.ModSounds.get("induction_furnace.loop");
            if (hum != null) level.playLocalSound(cx, top, cz, hum, SoundSource.BLOCKS, 0.25f, 1.1f, false);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == PairPart.LEFT ? LEFT_SHAPES.get(facing) : RIGHT_SHAPES.get(facing);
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
