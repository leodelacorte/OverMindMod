package com.modtek.factory;

import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.logistics.ConveyorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Poe virado para a esteira (se houver uma encostada, ele se vira sozinho). Clique com a peca para dizer o que fazer. */
public class RobotArmBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

    public RobotArmBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (c.getLevel().getBlockEntity(c.getClickedPos().relative(d)) instanceof ConveyorBlockEntity) return defaultBlockState().setValue(FACING, d);
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
    }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new RobotArmBlockEntity(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.ROBOT_ARM.get(), l.isClientSide ? (a, b, c, arm) -> arm.clientTick() : (a, b, c, arm) -> arm.tick());
    }

    /** Clique com um item passa por montar / fabricar / levar. Vazio: diz o que faz. Agachado: esvazia. */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(l.getBlockEntity(pos) instanceof RobotArmBlockEntity arm)) return InteractionResult.PASS;
        if (l.isClientSide) return InteractionResult.SUCCESS;
        ItemStack in = p.getItemInHand(hand);
        if (in.getItem() instanceof com.modtek.core.machine.UpgradeItem up) {
            if (arm.install(up.type) && !p.getAbilities().instabuild) in.shrink(1);
        } else if (!in.isEmpty()) {
            arm.cycle(in);
        } else if (p.isShiftKeyDown()) arm.setStep(null);
        p.displayClientMessage(arm.report(), true);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moving) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof RobotArmBlockEntity arm) {
            arm.drop();
            arm.dropUpgrades();
        }
        super.onRemove(s, l, pos, now, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.robot_arm").withStyle(ChatFormatting.AQUA));
    }
}
