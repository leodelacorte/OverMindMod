package com.modtek.automation;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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

public class MechanicalHarvesterBlock extends HorizontalDirectionalBlock implements EntityBlock {

    /** Luz no mundo so trabalhando (core/machine/MachineLight). */
    @Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return com.modtek.core.machine.MachineLight.of(level, pos, super.getLightEmission(state, level, pos));
    }

    /** Colisao gerada do proprio modelo (tools/gerar_formas.py). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return com.modtek.core.ModelShapes.get(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath(), state);
    }
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public MechanicalHarvesterBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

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
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MechanicalHarvesterBlockEntity be) {
            be.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.mechanical_harvester").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.mechanical_harvester.area").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MechanicalHarvesterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.MECHANICAL_HARVESTER.get()) return null;
        return level.isClientSide
                ? (lvl, p, st, be) -> ((MechanicalHarvesterBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((MechanicalHarvesterBlockEntity) be).serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                      net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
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
