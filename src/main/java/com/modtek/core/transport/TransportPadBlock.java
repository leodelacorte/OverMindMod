package com.modtek.core.transport;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;
import com.modtek.core.item.EngineeringWrenchItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloco baixo da Plataforma de Transporte. Chave inglesa: marca uma e clica na outra para ligar as duas. */
public class TransportPadBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);

    public TransportPadBlock(Properties props) {
        super(props);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof EngineeringWrenchItem)) {
            UtilityMachine.open(level, pos, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof TransportPadBlockEntity here)) return InteractionResult.PASS;
        var tag = held.getOrCreateTag();
        String dim = level.dimension().location().toString();
        BlockPos other = tag.contains("PadPos") && dim.equals(tag.getString("PadDim")) ? BlockPos.of(tag.getLong("PadPos")) : null;
        if (other != null && !other.equals(pos) && level.getBlockEntity(other) instanceof TransportPadBlockEntity there) {
            here.setLink(other);
            there.setLink(pos);
            tag.remove("PadPos");
            player.displayClientMessage(Component.translatable("message.modtek.pad.linked", here.travelCost()), true);
        } else {
            tag.putLong("PadPos", pos.asLong());
            tag.putString("PadDim", dim);
            player.displayClientMessage(Component.translatable("message.modtek.pad.marked"), true);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransportPadBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.TRANSPORT_PAD.get()) return null;
        return level.isClientSide
                ? (lvl, p, st, be) -> ((TransportPadBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((TransportPadBlockEntity) be).serverTick(lvl);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        UtilityMachine.placed(level, pos, by);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof UtilityMachine m) m.dropContents();
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) { return UtilityMachine.comparator(level, pos); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.transport_pad").withStyle(ChatFormatting.GRAY));
    }
}
