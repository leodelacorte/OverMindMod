package com.modtek.factory;

import java.util.List;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import org.jetbrains.annotations.Nullable;

/** Pedreira: a area de 9x9 fica na frente. Clique mostra o andamento; agachado alterna entre tudo e so minerios. */
public class QuarryBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public QuarryBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public void setPlacedBy(Level l, BlockPos pos, BlockState s, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof Player p && l.getBlockEntity(pos) instanceof QuarryBlockEntity be) be.setOwner(p.getUUID());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new QuarryBlockEntity(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        return l.isClientSide ? null : createTickerHelper(type, ModBlockEntities.QUARRY.get(), (a, b, c, be) -> be.tick());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!l.isClientSide && l.getBlockEntity(pos) instanceof QuarryBlockEntity be) {
            ItemStack in = p.getItemInHand(hand);
            if (in.getItem() instanceof com.modtek.core.machine.UpgradeItem up) {
                if (be.install(up.type) && !p.getAbilities().instabuild) in.shrink(1);
            } else if (p.isShiftKeyDown()) be.toggleOres();
            p.displayClientMessage(be.report(), true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moving) {
        if (!s.is(now.getBlock()) && !l.isClientSide && l.getBlockEntity(pos) instanceof QuarryBlockEntity be) {
            be.pending().forEach(x -> Block.popResource(l, pos, x));
            be.dropUpgrades();
        }
        super.onRemove(s, l, pos, now, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.quarry").withStyle(ChatFormatting.AQUA));
    }
}
