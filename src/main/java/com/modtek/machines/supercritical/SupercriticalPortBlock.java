package com.modtek.machines.supercritical;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.network.NetworkHooks;

/**
 * Porta da base da camara: Valvula de Fluido (resfriamento: canos ou balde) ou Tomada FE (saida de energia).
 * Repassa a capacidade do terminal; clique direito sem balde abre a tela do terminal.
 */
public class SupercriticalPortBlock extends Block implements EntityBlock {
    public static final BooleanProperty FORMED = SupercriticalControllerBlock.FORMED;
    private final boolean fluid;

    public SupercriticalPortBlock(Properties properties, boolean fluid) {
        super(properties);
        this.fluid = fluid;
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    public boolean isFluid() {
        return fluid;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupercriticalPortBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (fluid && FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof SupercriticalPortBlockEntity port) {
            SupercriticalControllerBlockEntity c = port.controller();
            if (c == null || !c.isFormed()) return InteractionResult.PASS;
            NetworkHooks.openScreen(sp, c, c.getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
