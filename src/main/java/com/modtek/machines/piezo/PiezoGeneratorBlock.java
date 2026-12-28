package com.modtek.machines.piezo;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/**
 * Gerador de Vibracao / Impacto, bloco 1x1 (modelo de tools/piezo/gerar_piezo.py). HAS_CRYSTAL mostra o cristal na
 * camara; ACTIVE acende o bloco logo apos um pulso. Clique direito com o Cristal Piezoeletrico encaixa; agachado
 * de mao vazia retira; senao abre a tela. Pulos/quedas em cima e pistoes encostados viram impactos.
 */
public class PiezoGeneratorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty HAS_CRYSTAL = BooleanProperty.create("has_crystal");
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(.5, 0, .5, 15.5, 13.5, 15.5),      // corpo e cantoneiras
            Block.box(.5, 14.5, .5, 15.5, 16, 15.5),     // placa de impacto
            Block.box(2, 13.5, 2, 14, 14.5, 14));        // molas e pino

    public PiezoGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HAS_CRYSTAL, false).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_CRYSTAL, ACTIVE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PiezoGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.PIEZO_GENERATOR.get()) {
            return null;
        }
        return level.isClientSide
                ? (BlockEntityTicker<T>) (BlockEntityTicker<PiezoGeneratorBlockEntity>) (lvl, p, st, be) -> be.clientTick()
                : (BlockEntityTicker<T>) (BlockEntityTicker<PiezoGeneratorBlockEntity>) (lvl, p, st, be) -> be.serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PiezoGeneratorBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.PIEZO_CRYSTAL.get()) && !be.hasCrystal()) {
            if (!level.isClientSide) be.insertCrystal(held);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (held.isEmpty() && player.isShiftKeyDown() && be.hasCrystal()) {
            if (!level.isClientSide) {
                ItemStack out = be.items().extractItem(0, 1, false);
                if (!player.getInventory().add(out)) player.drop(out, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            NetworkHooks.openScreen(sp, be, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Impacto direto no topo: jogador/mob pulando ou caindo, bloco caindo (areia, bigorna). */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        super.fallOn(level, state, pos, entity, fallDistance);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PiezoGeneratorBlockEntity be) {
            be.impactFromFall(entity, fallDistance);
        }
    }

    /** Pistao encostado: a cabeca aparece/some ou o pistao muda de estado do lado do bloco. */
    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (level.isClientSide) return;
        BlockState n = level.getBlockState(from);
        boolean piston = n.getBlock() instanceof PistonHeadBlock || n.getBlock() instanceof MovingPistonBlock
                || n.getBlock() instanceof PistonBaseBlock || block instanceof PistonHeadBlock || block instanceof MovingPistonBlock;
        if (piston && level.getBlockEntity(pos) instanceof PiezoGeneratorBlockEntity be) {
            be.impactFromPiston();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PiezoGeneratorBlockEntity be) {
            be.dropContents(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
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
