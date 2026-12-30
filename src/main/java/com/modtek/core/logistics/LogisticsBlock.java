package com.modtek.core.logistics;

import java.util.List;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Divisor, filtro, elevador, ponte, prensa e serra de esteira. */
public class LogisticsBlock extends ConveyorBlock {
    public final LogisticsPiece piece;

    public LogisticsBlock(Properties p, LogisticsPiece piece) {
        super(p);
        this.piece = piece;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return piece == LogisticsPiece.LIFT ? Shapes.block() : super.getShape(s, l, p, c);
    }

    /**
     * Filtro: com item na mao marca o item; de mao vazia mostra a lista; agachado de mao vazia limpa.
     * Elevador agachado de mao vazia: sobe ou desce. Serra agachado de mao vazia: troca o corte.
     */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(l.getBlockEntity(pos) instanceof LogisticsBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = p.getItemInHand(hand);
        boolean belt = held.getItem() instanceof BlockItem b && b.getBlock() instanceof ConveyorBlock;
        Component said = null;
        if (piece == LogisticsPiece.BENCH && held.is(com.modtek.core.ModItems.ASSEMBLY_DRONE.get())) {
            if (!l.isClientSide) {
                if (be.addDrone() && !p.getAbilities().instabuild) held.shrink(1);
                said = be.benchState();
            }
        } else if (piece == LogisticsPiece.BENCH && held.isEmpty() && p.isShiftKeyDown()) {
            if (!l.isClientSide) {
                ItemStack back = be.takeBack();
                if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false);
                said = be.benchState();
            }
        } else if (piece == LogisticsPiece.FILTER && !belt) {
            if (!l.isClientSide) said = !held.isEmpty() ? be.mark(held) : p.isShiftKeyDown() ? be.clearMarks() : be.marked();
        } else if (held.isEmpty() && p.isShiftKeyDown() && piece == LogisticsPiece.LIFT) {
            if (!l.isClientSide) said = be.toggleLift();
        } else if (held.isEmpty() && p.isShiftKeyDown() && piece == LogisticsPiece.SAW) {
            if (!l.isClientSide) said = be.nextCut();
        } else {
            return super.use(s, l, pos, p, hand, hit);
        }
        if (said != null) p.displayClientMessage(said, true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        if (!l.isClientSide && piece == LogisticsPiece.LIFT && l.getBlockEntity(pos) instanceof LogisticsBlockEntity be) be.joinColumn();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
        if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof LogisticsBlockEntity be) be.dropInside();
        super.onRemove(s, l, pos, now, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek." + piece.id).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.conveyor.power").withStyle(ChatFormatting.GOLD));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new LogisticsBlockEntity(pos, s); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return t != ModBlockEntities.LOGISTICS.get() ? null : (lv, p, st, be) -> ((LogisticsBlockEntity) be).tick();
    }
}
