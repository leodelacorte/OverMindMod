package com.modtek.core.energy;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Cubo de Energia (Bateria T1..T4). Face frontal (FACING) = saida automatica; demais faces = entrada.
 */
public class EnergyCubeBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private final int tier;

    public EnergyCubeBlock(Properties props, int tier) {
        super(props);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public int tier() { return tier; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnergyCubeBlockEntity be) {
            chargeHeld(be, player.getItemInHand(hand));
            int pct = be.capacity() > 0 ? Math.round(be.energy() * 100f / be.capacity()) : 0;
            player.displayClientMessage(Component.translatable("text.modtek.energy_cube_block.1", tier, EnergyCubeBlockEntity.formatFe(be.energy()), EnergyCubeBlockEntity.formatFe(be.capacity()), pct, state.getValue(FACING).getName().toUpperCase())
                    .withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Passa FE do cubo para a ferramenta que o jogador esta segurando. */
    private static void chargeHeld(EnergyCubeBlockEntity be, ItemStack held) {
        if (held.isEmpty() || held.getItem() instanceof net.minecraft.world.item.BlockItem) return;
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(from ->
                held.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).ifPresent(to -> {
                    for (int i = 0; i < 1000; i++) {                       // o cubo entrega em parcelas
                        int can = to.receiveEnergy(from.extractEnergy(Integer.MAX_VALUE, true), true);
                        if (can <= 0) break;
                        to.receiveEnergy(from.extractEnergy(can, false), false);
                    }
                }));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        int stored = 0;
        CompoundTag bet = stack.getTagElement("BlockEntityTag");
        if (bet != null) stored = bet.getInt("Energy");
        int cap = EnergyCubeBlockEntity.CAPACITY[tier];
        int rate = EnergyCubeBlockEntity.TRANSFER[tier];
        tip.add(Component.translatable("text.modtek.cube.charge", EnergyCubeBlockEntity.formatFe(stored), EnergyCubeBlockEntity.formatFe(cap))
                .withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("text.modtek.cube.rate", EnergyCubeBlockEntity.formatFe(rate)).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("text.modtek.cube.faces").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyCubeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.ENERGY_CUBE.get()) return null;
        return (lvl, p, st, be) -> ((EnergyCubeBlockEntity) be).serverTick(lvl);
    }
}
