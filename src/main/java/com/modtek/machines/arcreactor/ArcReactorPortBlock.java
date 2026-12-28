package com.modtek.machines.arcreactor;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.network.NetworkHooks;

/**
 * Portas da base do Reator de Arco: Entrada de Gas Nobre (capsulas por funil ou clique; ou fluido de outro mod),
 * Entrada de Refrigerante (cano ou balde) e Tomada FE. Clique direito sem nada util abre a tela do terminal.
 */
public class ArcReactorPortBlock extends Block implements EntityBlock {
    public static final BooleanProperty FORMED = ArcReactorControllerBlock.FORMED;
    public enum Kind { GAS, COOLANT, ENERGY }

    private final Kind kind;

    public ArcReactorPortBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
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

    public Kind kind() {
        return kind;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcReactorPortBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind != Kind.ENERGY && FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        ItemStack held = player.getItemInHand(hand);
        if (kind == Kind.GAS && ArcGas.of(held) != ArcGas.NONE && level.getBlockEntity(pos) instanceof ArcReactorPortBlockEntity port) {
            if (!level.isClientSide) {
                IItemHandler h = port.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
                if (h != null) player.setItemInHand(hand, ItemHandlerHelper.insertItem(h, held, false));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof ArcReactorPortBlockEntity port) {
            ArcReactorControllerBlockEntity c = port.controller();
            if (c == null || !c.isFormed()) return InteractionResult.PASS;
            NetworkHooks.openScreen(sp, c, c.getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
