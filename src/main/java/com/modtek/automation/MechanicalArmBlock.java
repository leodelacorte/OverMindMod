package com.modtek.automation;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MechanicalArmBlock extends Block implements EntityBlock {

    /** Luz no mundo so trabalhando (core/machine/MachineLight). */
    @Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return com.modtek.core.machine.MachineLight.of(level, pos, super.getLightEmission(state, level, pos));
    }
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 4, 15),
            Block.box(4, 4, 4, 12, 10, 12)
    );

    public MechanicalArmBlock(Properties props) {
        super(props);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MechanicalArmBlockEntity be) {
            be.dropHeld();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.mechanical_arm").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.mechanical_arm.link").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MechanicalArmBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.MECHANICAL_ARM.get()) return null;
        return level.isClientSide
                ? (lvl, p, st, be) -> ((MechanicalArmBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((MechanicalArmBlockEntity) be).serverTick(lvl);
    }

    /** Disco de Rotina: clicar com ele ensina a rotina; agachar com a mao vazia devolve o disco. */
    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                      net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MechanicalArmBlockEntity be)) return net.minecraft.world.InteractionResult.PASS;
        ItemStack inHand = player.getItemInHand(hand);
        if (inHand.getItem() instanceof RoutineDiscItem) {
            if (!level.isClientSide) {
                int n = RoutineDiscItem.steps(inHand).size();
                if (be.insertDisc(inHand)) {
                    inHand.shrink(1);
                    player.displayClientMessage(Component.translatable("message.modtek.routine.taught", n).withStyle(ChatFormatting.AQUA), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.modtek.routine.cant").withStyle(ChatFormatting.RED), true);
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (inHand.isEmpty() && player.isShiftKeyDown() && be.hasDisc()) {
            if (!level.isClientSide) player.getInventory().placeItemBackInInventory(be.ejectDisc());
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (inHand.getItem() instanceof com.modtek.core.item.EngineeringWrenchItem) return net.minecraft.world.InteractionResult.PASS;   // a chave liga origem/destino
        com.modtek.core.machine.UtilityMachine.open(level, pos, player);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        com.modtek.core.machine.UtilityMachine.placed(level, pos, by);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return com.modtek.core.machine.UtilityMachine.comparator(level, pos);
    }
}
