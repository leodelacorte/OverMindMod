package com.modtek.surgery;

import com.modtek.datacenter.DataLinkBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Controlador da Camara Cirurgica (Fase 4, multibloco 3x4x3, ver {@link SurgicalStructure}). Fica no centro da
 * frente da base, virado para fora; liga no Data-Center por cabo/fibra (e um no da rede). Clique abre o painel.
 * Formada, a camara inteira e desenhada pelo {@code SurgicalChamberRenderer} e as pecas ficam invisiveis.
 */
public class SurgicalChamberBlock extends HorizontalDirectionalBlock implements EntityBlock, DataLinkBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public SurgicalChamberBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SurgicalChamberBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return (l, p, s, be) -> {
                if (be instanceof SurgicalChamberBlockEntity c) c.clientTick(l);
            };
        }
        return (l, p, s, be) -> {
            if (be instanceof SurgicalChamberBlockEntity c && l instanceof ServerLevel sl) c.serverTick(sl);
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof SurgicalChamberBlockEntity be) {
            if (!be.isFormed()) {
                com.modtek.core.machine.MultiblockPlans.use(sp, pos);
                BlockPos bad = SurgicalStructure.firstWrong(level, pos, state.getValue(FACING));
                if (bad != null) sp.displayClientMessage(Component.translatable("surgery.modtek.build_hint",
                        bad.getX(), bad.getY(), bad.getZ()).withStyle(ChatFormatting.GOLD), true);
            }
            net.minecraftforge.network.NetworkHooks.openScreen(sp, be, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SurgicalChamberBlockEntity be) be.onBroken();
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.surgical.req").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.surgical.use").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** O controlador ilumina a sala com a maquina trabalhando (LitMultiblock). */
    @Override
    public int getLightEmission(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return com.modtek.core.machine.LitMultiblock.of(level, pos, super.getLightEmission(state, level, pos));
    }
}
